package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campuscat.common.BizException;
import com.campuscat.config.WxService;
import com.campuscat.dto.ReportCreateDTO;
import com.campuscat.dto.ReportHandleDTO;
import com.campuscat.entity.Cat;
import com.campuscat.entity.CheckinRecord;
import com.campuscat.entity.ContentReport;
import com.campuscat.entity.RescueReport;
import com.campuscat.entity.User;
import com.campuscat.mapper.CatMapper;
import com.campuscat.mapper.CheckinRecordMapper;
import com.campuscat.mapper.ContentReportMapper;
import com.campuscat.mapper.RescueReportMapper;
import com.campuscat.mapper.UserMapper;
import com.campuscat.security.UserContext;
import com.campuscat.util.TextUtil;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.ReportVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * UGC 内容举报服务：用户举报 → 管理端审核处理 → 结果回显，形成闭环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ContentReportMapper reportMapper;
    private final CatMapper catMapper;
    private final CheckinRecordMapper checkinMapper;
    private final RescueReportMapper rescueMapper;
    private final UserMapper userMapper;
    private final WxService wxService;

    @Transactional
    public Long create(ReportCreateDTO dto) {
        User user = UserContext.require();
        if (user.getStatus() != null && user.getStatus() == 1) throw BizException.forbidden("账号已被禁用");

        int type = dto.getTargetType();
        if (type < 1 || type > 3) throw BizException.param("举报对象类型非法");
        if (resolveTargetTitle(type, dto.getTargetId()) == null) throw BizException.notFound("被举报内容");

        // 同一用户对同一内容的待处理举报去重，避免刷屏
        Long dup = reportMapper.selectCount(new LambdaQueryWrapper<ContentReport>()
                .eq(ContentReport::getReporterId, user.getId())
                .eq(ContentReport::getTargetType, type)
                .eq(ContentReport::getTargetId, dto.getTargetId())
                .eq(ContentReport::getStatus, 0));
        if (dup != null && dup > 0) throw BizException.param("该内容已提交过举报，请等待处理");

        if (!wxService.msgSecCheck(dto.getReason(), null)) throw BizException.contentRisk();

        ContentReport r = new ContentReport();
        r.setReporterId(user.getId());
        r.setTargetType(type);
        r.setTargetId(dto.getTargetId());
        r.setReason(dto.getReason().trim());
        r.setStatus(0);
        r.setCreatedAt(LocalDateTime.now());
        reportMapper.insert(r);
        log.info("内容举报: user={}, id={}, target={}:{}", user.getId(), r.getId(), type, dto.getTargetId());
        return r.getId();
    }

    /** 我的举报 */
    public PageVO<ReportVO> my(int page, int size) {
        User user = UserContext.require();
        Page<ContentReport> p = reportMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ContentReport>()
                        .eq(ContentReport::getReporterId, user.getId())
                        .orderByDesc(ContentReport::getId));
        return pageVO(p, page, size);
    }

    /** 管理端举报列表 */
    public PageVO<ReportVO> adminList(Integer status, int page, int size) {
        UserContext.requireAdmin();
        LambdaQueryWrapper<ContentReport> qw = new LambdaQueryWrapper<ContentReport>()
                .orderByDesc(ContentReport::getId);
        if (status != null) qw.eq(ContentReport::getStatus, status);
        Page<ContentReport> p = reportMapper.selectPage(new Page<>(page, size), qw);
        return pageVO(p, page, size);
    }

    /** 管理端处理举报：1 已处理 / 2 已忽略 */
    @Transactional
    public void handle(Long id, ReportHandleDTO dto) {
        User admin = UserContext.requireAdmin();
        ContentReport r = reportMapper.selectById(id);
        if (r == null) throw BizException.notFound("举报");
        if (r.getStatus() != 0) throw BizException.param("该举报已处理过");
        if (dto.getStatus() != 1 && dto.getStatus() != 2) {
            throw BizException.param("处理结果仅支持 1已处理 / 2已忽略");
        }
        r.setStatus(dto.getStatus());
        r.setHandlerId(admin.getId());
        r.setHandleResult(dto.getHandleResult());
        r.setHandledAt(LocalDateTime.now());
        reportMapper.updateById(r);
        log.info("举报处理: admin={}, report={}, status={}", admin.getId(), id, r.getStatus());
    }

    private PageVO<ReportVO> pageVO(Page<ContentReport> p, int page, int size) {
        List<ReportVO> list = p.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    public ReportVO toVO(ContentReport r) {
        ReportVO vo = new ReportVO();
        vo.setId(r.getId());
        vo.setReporterId(r.getReporterId());
        vo.setTargetType(r.getTargetType());
        vo.setTargetTypeText(targetTypeText(r.getTargetType()));
        vo.setTargetId(r.getTargetId());
        vo.setTargetTitle(resolveTargetTitle(r.getTargetType(), r.getTargetId()));
        vo.setReason(r.getReason());
        vo.setStatus(r.getStatus());
        vo.setStatusText(statusText(r.getStatus()));
        vo.setHandleResult(r.getHandleResult());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setTimeText(TextUtil.fmt(r.getCreatedAt()));
        User reporter = userMapper.selectById(r.getReporterId());
        if (reporter != null) vo.setReporterNickname(reporter.getNickname());
        return vo;
    }

    private String resolveTargetTitle(Integer type, Long id) {
        if (type == null || id == null) return null;
        if (type == 1) {
            Cat c = catMapper.selectById(id);
            return c == null ? null : "猫咪档案：" + c.getName();
        }
        if (type == 2) {
            CheckinRecord c = checkinMapper.selectById(id);
            return c == null ? null : "打卡记录 #" + id;
        }
        if (type == 3) {
            RescueReport r = rescueMapper.selectById(id);
            if (r == null) return null;
            String d = r.getDescription() == null ? "" : r.getDescription();
            return "求助上报：" + (d.length() > 20 ? d.substring(0, 20) + "…" : d);
        }
        return null;
    }

    private String targetTypeText(Integer type) {
        if (type == null) return "未知";
        if (type == 1) return "猫咪档案";
        if (type == 2) return "打卡记录";
        if (type == 3) return "求助上报";
        return "未知";
    }

    private String statusText(Integer status) {
        if (status == null) return "待处理";
        if (status == 1) return "已处理";
        if (status == 2) return "已忽略";
        return "待处理";
    }
}
