package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campuscat.common.BizException;
import com.campuscat.common.JsonUtil;
import com.campuscat.config.WxService;
import com.campuscat.dto.CatSaveDTO;
import com.campuscat.entity.Cat;
import com.campuscat.entity.RescueReport;
import com.campuscat.entity.User;
import com.campuscat.mapper.CatMapper;
import com.campuscat.mapper.RescueReportMapper;
import com.campuscat.mapper.ReviewLogMapper;
import com.campuscat.security.UserContext;
import com.campuscat.util.TextUtil;
import com.campuscat.vo.CatVO;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.RescueVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 猫咪档案服务：先审后显
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatService {

    private final CatMapper catMapper;
    private final RescueReportMapper rescueMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final WxService wxService;
    private final RescueService rescueService;

    /** 公开图鉴：仅已上架 */
    public PageVO<CatVO> list(String keyword, int page, int size) {
        LambdaQueryWrapper<Cat> qw = new LambdaQueryWrapper<Cat>()
                .eq(Cat::getStatus, 1)
                .orderByDesc(Cat::getId);
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.and(w -> w.like(Cat::getName, keyword.trim())
                    .or().like(Cat::getColor, keyword.trim())
                    .or().like(Cat::getHaunt, keyword.trim()));
        }
        Page<Cat> p = catMapper.selectPage(new Page<>(page, size), qw);
        List<CatVO> list = p.getRecords().stream().map(c -> toVO(c, false)).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    /** 猫咪详情：公开仅可见已上架；本人/管理员可见全部状态 */
    public CatVO detail(Long id) {
        Cat cat = catMapper.selectById(id);
        if (cat == null) throw BizException.notFound("猫咪档案");
        User current = UserContext.get();
        boolean privileged = current != null
                && (current.getRole() == 1 || cat.getCreatedBy().equals(current.getId()));
        if (cat.getStatus() != 1 && !privileged) throw BizException.notFound("猫咪档案");

        CatVO vo = toVO(cat, privileged);
        // 关联求助记录（已审核的非驳回状态）
        List<RescueReport> reports = rescueMapper.selectList(new LambdaQueryWrapper<RescueReport>()
                .eq(RescueReport::getCatId, id)
                .in(RescueReport::getStatus, 1, 2)
                .orderByDesc(RescueReport::getCreatedAt)
                .last("LIMIT 5"));
        vo.setRelatedReports(reports.stream().map(rescueService::toVO).collect(Collectors.toList()));
        return vo;
    }

    /** 新建档案（待审核） */
    @Transactional
    public Long create(CatSaveDTO dto) {
        User user = UserContext.require();
        if (user.getStatus() != null && user.getStatus() == 1) throw BizException.forbidden("账号已被禁用");

        // 内容安全：合并文本校验一次
        String text = String.join(" ", dto.getName(),
                dto.getFeatures() == null ? "" : dto.getFeatures(),
                dto.getHaunt() == null ? "" : dto.getHaunt());
        if (!wxService.msgSecCheck(text, null)) throw BizException.contentRisk();

        Cat cat = new Cat();
        applyDTO(cat, dto);
        cat.setStatus(0);
        cat.setCreatedBy(user.getId());
        cat.setCreatedAt(LocalDateTime.now());
        cat.setUpdatedAt(LocalDateTime.now());
        catMapper.insert(cat);
        log.info("猫咪档案提交: user={}, cat={}, name={}", user.getId(), cat.getId(), cat.getName());
        return cat.getId();
    }

    /** 更新档案：本人或管理员；更新后重新进入待审 */
    @Transactional
    public void update(Long id, CatSaveDTO dto) {
        User user = UserContext.require();
        Cat cat = catMapper.selectById(id);
        if (cat == null) throw BizException.notFound("猫咪档案");
        boolean isOwner = cat.getCreatedBy().equals(user.getId());
        boolean isAdmin = user.getRole() != null && user.getRole() == 1;
        if (!isOwner && !isAdmin) throw BizException.forbidden("只能编辑自己创建的档案");

        String text = String.join(" ", dto.getName(),
                dto.getFeatures() == null ? "" : dto.getFeatures(),
                dto.getHaunt() == null ? "" : dto.getHaunt());
        if (!wxService.msgSecCheck(text, null)) throw BizException.contentRisk();

        applyDTO(cat, dto);
        // 本人修改需重新审核；管理员直接上架
        cat.setStatus(isAdmin ? 1 : 0);
        cat.setUpdatedAt(LocalDateTime.now());
        catMapper.updateById(cat);
    }

    /** 我提交的档案 */
    public PageVO<CatVO> my(int page, int size) {
        User user = UserContext.require();
        Page<Cat> p = catMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Cat>()
                        .eq(Cat::getCreatedBy, user.getId())
                        .orderByDesc(Cat::getId));
        List<CatVO> list = p.getRecords().stream()
                .map(c -> toVO(c, true)).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    /** 管理端：全量列表（含各状态） */
    public PageVO<CatVO> adminList(Integer status, int page, int size) {
        UserContext.requireAdmin();
        LambdaQueryWrapper<Cat> qw = new LambdaQueryWrapper<Cat>().orderByDesc(Cat::getId);
        if (status != null) qw.eq(Cat::getStatus, status);
        Page<Cat> p = catMapper.selectPage(new Page<>(page, size), qw);
        List<CatVO> list = p.getRecords().stream().map(c -> toVO(c, true)).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    /** 管理端：状态调整（上架/离校等） */
    public void adminSetStatus(Long id, Integer status) {
        UserContext.requireAdmin();
        Cat cat = catMapper.selectById(id);
        if (cat == null) throw BizException.notFound("猫咪档案");
        cat.setStatus(status);
        cat.setUpdatedAt(LocalDateTime.now());
        catMapper.updateById(cat);
    }

    // ========== 内部 ==========

    private void applyDTO(Cat cat, CatSaveDTO dto) {
        cat.setName(dto.getName().trim());
        cat.setCoverImg(dto.getCoverImg());
        cat.setPhotos(JsonUtil.toJson(dto.getPhotos()));
        cat.setGender(dto.getGender() == null ? 0 : dto.getGender());
        cat.setColor(dto.getColor());
        cat.setFeatures(dto.getFeatures());
        cat.setHealthStatus(dto.getHealthStatus());
        cat.setSterilized(dto.getSterilized() == null ? 0 : dto.getSterilized());
        cat.setHaunt(dto.getHaunt());
    }

    public CatVO toVO(Cat cat, boolean privileged) {
        CatVO vo = new CatVO();
        vo.setId(cat.getId());
        vo.setName(cat.getName());
        vo.setCoverImg(cat.getCoverImg());
        vo.setPhotos(JsonUtil.toList(cat.getPhotos()));
        vo.setGender(cat.getGender());
        vo.setGenderText(TextUtil.genderText(cat.getGender()));
        vo.setColor(cat.getColor());
        vo.setFeatures(cat.getFeatures());
        vo.setHealthStatus(cat.getHealthStatus());
        vo.setSterilized(cat.getSterilized());
        vo.setSterilizedText(TextUtil.sterilizedText(cat.getSterilized()));
        vo.setHaunt(cat.getHaunt());
        vo.setStatus(cat.getStatus());
        vo.setStatusText(TextUtil.catStatusText(cat.getStatus()));
        vo.setCreatedBy(cat.getCreatedBy());
        vo.setCreatedAt(cat.getCreatedAt());
        if (privileged && cat.getStatus() == 2) {
            // 查最近一次驳回原因
            com.campuscat.entity.ReviewLog log2 = reviewLogMapper.selectOne(
                    new LambdaQueryWrapper<com.campuscat.entity.ReviewLog>()
                            .eq(com.campuscat.entity.ReviewLog::getTargetType, 2)
                            .eq(com.campuscat.entity.ReviewLog::getTargetId, cat.getId())
                            .eq(com.campuscat.entity.ReviewLog::getAction, 2)
                            .orderByDesc(com.campuscat.entity.ReviewLog::getId)
                            .last("LIMIT 1"));
            if (log2 != null) vo.setRejectReason(log2.getReason());
        }
        return vo;
    }
}
