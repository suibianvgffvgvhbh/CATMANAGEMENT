package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campuscat.common.BizException;
import com.campuscat.common.JsonUtil;
import com.campuscat.config.WxService;
import com.campuscat.dto.RescueCreateDTO;
import com.campuscat.entity.Cat;
import com.campuscat.entity.FeedingPoint;
import com.campuscat.entity.RescueReport;
import com.campuscat.entity.User;
import com.campuscat.mapper.CatMapper;
import com.campuscat.mapper.FeedingPointMapper;
import com.campuscat.mapper.RescueReportMapper;
import com.campuscat.mapper.ReviewLogMapper;
import com.campuscat.mapper.UserMapper;
import com.campuscat.security.UserContext;
import com.campuscat.util.TextUtil;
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
 * 求助上报服务：伤病求助，先审后显
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RescueService {

    private final RescueReportMapper rescueMapper;
    private final CatMapper catMapper;
    private final FeedingPointMapper pointMapper;
    private final UserMapper userMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final WxService wxService;

    @Transactional
    public Long create(RescueCreateDTO dto) {
        User user = UserContext.require();
        if (user.getStatus() != null && user.getStatus() == 1) throw BizException.forbidden("账号已被禁用");

        // 关联猫咪校验
        if (dto.getCatId() != null) {
            Cat cat = catMapper.selectById(dto.getCatId());
            if (cat == null) throw BizException.notFound("关联猫咪");
        }
        // 关联点位校验（小程序端「关联点位」为可选项，传了就必须真实存在）
        if (dto.getPointId() != null) {
            FeedingPoint point = pointMapper.selectById(dto.getPointId());
            if (point == null) throw BizException.notFound("关联投喂点位");
        }

        // 内容安全（联系方式不参与文本检测，避免手机号被误判）
        String text = dto.getDescription() + " " + (dto.getAddressDesc() == null ? "" : dto.getAddressDesc());
        if (!wxService.msgSecCheck(text, null)) throw BizException.contentRisk();

        if (dto.getUrgency() < 0 || dto.getUrgency() > 2) throw BizException.param("紧急程度非法");

        RescueReport report = new RescueReport();
        report.setReporterId(user.getId());
        report.setCatId(dto.getCatId());
        report.setPointId(dto.getPointId());
        report.setDescription(dto.getDescription().trim());
        report.setImages(JsonUtil.toJson(dto.getImages()));
        report.setLat(dto.getLat());
        report.setLng(dto.getLng());
        report.setAddressDesc(dto.getAddressDesc());
        report.setContact(trimToNull(dto.getContact()));
        report.setUrgency(dto.getUrgency());
        report.setStatus(0);
        report.setCreatedAt(LocalDateTime.now());
        rescueMapper.insert(report);
        log.info("求助上报: user={}, id={}, urgency={}", user.getId(), report.getId(), dto.getUrgency());
        return report.getId();
    }

    /** 我的上报 */
    public PageVO<RescueVO> my(int page, int size) {
        User user = UserContext.require();
        Page<RescueReport> p = rescueMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<RescueReport>()
                        .eq(RescueReport::getReporterId, user.getId())
                        .orderByDesc(RescueReport::getId));
        List<RescueVO> list = p.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    /** 管理端：按状态查询 */
    public PageVO<RescueVO> adminList(Integer status, int page, int size) {
        UserContext.requireAdmin();
        LambdaQueryWrapper<RescueReport> qw = new LambdaQueryWrapper<RescueReport>()
                .orderByDesc(RescueReport::getId);
        if (status != null) qw.eq(RescueReport::getStatus, status);
        Page<RescueReport> p = rescueMapper.selectPage(new Page<>(page, size), qw);
        List<RescueVO> list = p.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    public RescueReport mustGet(Long id) {
        RescueReport r = rescueMapper.selectById(id);
        if (r == null) throw BizException.notFound("求助上报");
        return r;
    }

    public RescueVO toVO(RescueReport r) {
        RescueVO vo = new RescueVO();
        vo.setId(r.getId());
        vo.setCatId(r.getCatId());
        vo.setPointId(r.getPointId());
        vo.setDescription(r.getDescription());
        vo.setImages(JsonUtil.toList(r.getImages()));
        vo.setAddressDesc(r.getAddressDesc());
        vo.setContact(r.getContact());
        vo.setUrgency(r.getUrgency());
        vo.setUrgencyText(TextUtil.urgencyText(r.getUrgency()));
        vo.setStatus(r.getStatus());
        vo.setStatusText(TextUtil.rescueStatusText(r.getStatus()));
        vo.setHandleResult(r.getHandleResult());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setTimeText(TextUtil.fmt(r.getCreatedAt()));
        if (r.getCatId() != null) {
            Cat cat = catMapper.selectById(r.getCatId());
            if (cat != null) vo.setCatName(cat.getName());
        }
        if (r.getPointId() != null) {
            FeedingPoint point = pointMapper.selectById(r.getPointId());
            if (point != null) vo.setPointName(point.getName());
        }
        User reporter = userMapper.selectById(r.getReporterId());
        if (reporter != null) vo.setReporterNickname(reporter.getNickname());
        if (r.getStatus() == 3) {
            // 查驳回原因
            com.campuscat.entity.ReviewLog log2 = reviewLogMapper.selectOne(
                    new LambdaQueryWrapper<com.campuscat.entity.ReviewLog>()
                            .eq(com.campuscat.entity.ReviewLog::getTargetType, 1)
                            .eq(com.campuscat.entity.ReviewLog::getTargetId, r.getId())
                            .eq(com.campuscat.entity.ReviewLog::getAction, 2)
                            .orderByDesc(com.campuscat.entity.ReviewLog::getId)
                            .last("LIMIT 1"));
            if (log2 != null) vo.setRejectReason(log2.getReason());
        }
        return vo;
    }

    private String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
