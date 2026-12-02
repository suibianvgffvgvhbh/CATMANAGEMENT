package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campuscat.common.BizException;
import com.campuscat.common.JsonUtil;
import com.campuscat.config.WxService;
import com.campuscat.dto.RescueStatusDTO;
import com.campuscat.dto.ReviewActionDTO;
import com.campuscat.entity.*;
import com.campuscat.mapper.*;
import com.campuscat.security.UserContext;
import com.campuscat.util.TextUtil;
import com.campuscat.vo.ReviewItemVO;
import com.campuscat.vo.StatsVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 管理端服务：审核中心 / 处理闭环 / 数据看板
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {

    private final RescueReportMapper rescueMapper;
    private final CatMapper catMapper;
    private final CheckinRecordMapper checkinMapper;
    private final FeedingPointMapper pointMapper;
    private final UserMapper userMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final WxService wxService;

    /**
     * 待审列表：status=PENDING 合并求助上报 + 猫咪档案；status=1 时返回处理中的求助
     */
    public List<ReviewItemVO> reviews(String type, String status) {
        UserContext.requireAdmin();
        List<ReviewItemVO> items = new ArrayList<>();

        boolean wantRescue = type == null || "RESCUE".equalsIgnoreCase(type);
        boolean wantCat = type == null || "CAT".equalsIgnoreCase(type);

        if (wantRescue) {
            int rescueStatus = "PROCESSING".equalsIgnoreCase(status) ? 1 : 0;
            List<RescueReport> list = rescueMapper.selectList(new LambdaQueryWrapper<RescueReport>()
                    .eq(RescueReport::getStatus, rescueStatus)
                    .orderByDesc(RescueReport::getUrgency)
                    .orderByDesc(RescueReport::getId)
                    .last("LIMIT 50"));
            for (RescueReport r : list) {
                ReviewItemVO vo = new ReviewItemVO();
                vo.setTargetType(1);
                vo.setTypeText("求助上报");
                vo.setTargetId(r.getId());
                vo.setTitle("【" + TextUtil.urgencyText(r.getUrgency()) + "】猫咪伤病求助");
                vo.setSummary(r.getDescription());
                vo.setImages(JsonUtil.toList(r.getImages()));
                vo.setUrgency(r.getUrgency());
                vo.setUrgencyText(TextUtil.urgencyText(r.getUrgency()));
                vo.setStatus(r.getStatus());
                vo.setStatusText(TextUtil.rescueStatusText(r.getStatus()));
                vo.setCreatedAt(r.getCreatedAt());
                vo.setTimeText(TextUtil.fmt(r.getCreatedAt()));
                User reporter = userMapper.selectById(r.getReporterId());
                if (reporter != null) vo.setReporterNickname(reporter.getNickname());
                items.add(vo);
            }
        }
        if (wantCat && !"PROCESSING".equalsIgnoreCase(status)) {
            List<Cat> list = catMapper.selectList(new LambdaQueryWrapper<Cat>()
                    .eq(Cat::getStatus, 0)
                    .orderByDesc(Cat::getId)
                    .last("LIMIT 50"));
            for (Cat c : list) {
                ReviewItemVO vo = new ReviewItemVO();
                vo.setTargetType(2);
                vo.setTypeText("猫咪档案");
                vo.setTargetId(c.getId());
                vo.setTitle("新档案：" + c.getName());
                vo.setSummary((c.getColor() == null ? "" : c.getColor() + " · ")
                        + (c.getFeatures() == null ? "" : c.getFeatures()));
                vo.setImages(JsonUtil.toList(c.getPhotos()));
                vo.setStatus(c.getStatus());
                vo.setStatusText(TextUtil.catStatusText(c.getStatus()));
                vo.setCreatedAt(c.getCreatedAt());
                vo.setTimeText(TextUtil.fmt(c.getCreatedAt()));
                User creator = userMapper.selectById(c.getCreatedBy());
                if (creator != null) vo.setReporterNickname(creator.getNickname());
                items.add(vo);
            }
        }
        items.sort(Comparator.comparing(ReviewItemVO::getCreatedAt).reversed());
        return items;
    }

    /**
     * 审核动作：targetType 1 上报 / 2 档案 / 3 打卡；action APPROVE / REJECT / DELETE
     */
    @Transactional
    public void review(Integer targetType, Long targetId, ReviewActionDTO dto) {
        User admin = UserContext.requireAdmin();
        String action = dto.getAction() == null ? "" : dto.getAction().toUpperCase();
        int actionCode;
        String notifyResult = null;

        switch (action) {
            case "APPROVE": actionCode = 1; break;
            case "REJECT":
                actionCode = 2;
                if (dto.getReason() == null || dto.getReason().trim().isEmpty()) {
                    throw BizException.param("驳回时必须填写原因");
                }
                break;
            case "DELETE": actionCode = 3; break;
            default: throw BizException.param("action 仅支持 APPROVE/REJECT/DELETE");
        }

        String targetOpenid = null;
        String page = "pages/profile/index";

        if (targetType == 1) {          // 求助上报
            RescueReport r = rescueMapper.selectById(targetId);
            if (r == null) throw BizException.notFound("求助上报");
            if (r.getStatus() != 0) throw BizException.param("该上报已处理过");
            r.setStatus(actionCode == 1 ? 1 : 3);
            r.setHandlerId(admin.getId());
            r.setHandledAt(LocalDateTime.now());
            if (actionCode == 2) r.setHandleResult("已驳回：" + dto.getReason());
            rescueMapper.updateById(r);
            User reporter = userMapper.selectById(r.getReporterId());
            if (reporter != null) targetOpenid = reporter.getOpenid();
            notifyResult = actionCode == 1 ? "审核通过，管理员已开始处理" : "很遗憾未通过审核：" + dto.getReason();
            page = "packageDetail/pages/my-reports/index";
        } else if (targetType == 2) {   // 猫咪档案
            Cat c = catMapper.selectById(targetId);
            if (c == null) throw BizException.notFound("猫咪档案");
            if (c.getStatus() != 0) throw BizException.param("该档案已审核过");
            c.setStatus(actionCode == 1 ? 1 : 2);
            c.setUpdatedAt(LocalDateTime.now());
            catMapper.updateById(c);
            User creator = userMapper.selectById(c.getCreatedBy());
            if (creator != null) targetOpenid = creator.getOpenid();
            notifyResult = actionCode == 1 ? "猫咪「" + c.getName() + "」档案已上架" : "很遗憾未通过审核：" + dto.getReason();
            page = "packageDetail/pages/my-reports/index?tab=cats";
        } else if (targetType == 3) {   // 打卡记录删除
            CheckinRecord r = checkinMapper.selectById(targetId);
            if (r == null) throw BizException.notFound("打卡记录");
            r.setStatus(2);
            checkinMapper.updateById(r);
        } else {
            throw BizException.param("targetType 非法");
        }

        // 审计留痕
        ReviewLog rl = new ReviewLog();
        rl.setAdminId(admin.getId());
        rl.setTargetType(targetType);
        rl.setTargetId(targetId);
        rl.setAction(actionCode);
        rl.setReason(dto.getReason());
        rl.setCreatedAt(LocalDateTime.now());
        reviewLogMapper.insert(rl);

        // 订阅消息通知提交者（尽力而为）
        if (targetOpenid != null && notifyResult != null) {
            Map<String, Map<String, String>> data = new HashMap<>();
            data.put("thing1", v(notifyResult.length() > 20 ? notifyResult.substring(0, 20) : notifyResult));
            data.put("phrase2", v(actionCode == 1 ? "通过" : "驳回"));
            data.put("time3", v(TextUtil.fmt(LocalDateTime.now())));
            wxService.sendSubscribeMessage(wxService.getTmplReviewResult(), targetOpenid, page, data);
        }
    }

    /** 求助处理进展：1 处理中 / 2 已解决 */
    @Transactional
    public void updateRescueStatus(Long id, RescueStatusDTO dto) {
        User admin = UserContext.requireAdmin();
        RescueReport r = rescueMapper.selectById(id);
        if (r == null) throw BizException.notFound("求助上报");
        if (dto.getStatus() != 1 && dto.getStatus() != 2) throw BizException.param("状态仅支持 1处理中 / 2已解决");
        if (r.getStatus() == 0) throw BizException.param("请先完成审核");
        if (r.getStatus() == 3) throw BizException.param("已驳回的上报不能流转");

        r.setStatus(dto.getStatus());
        r.setHandlerId(admin.getId());
        r.setHandledAt(LocalDateTime.now());
        if (dto.getHandleResult() != null) r.setHandleResult(dto.getHandleResult());
        rescueMapper.updateById(r);

        // 通知求助人
        User reporter = userMapper.selectById(r.getReporterId());
        if (reporter != null) {
            Map<String, Map<String, String>> data = new HashMap<>();
            data.put("thing1", v(dto.getStatus() == 2 ? "您上报的求助已解决" : "您上报的求助正在处理中"));
            data.put("phrase2", v(dto.getStatus() == 2 ? "已解决" : "处理中"));
            data.put("time3", v(TextUtil.fmt(LocalDateTime.now())));
            wxService.sendSubscribeMessage(wxService.getTmplRescueProgress(),
                    reporter.getOpenid(), "packageDetail/pages/my-reports/index", data);
        }
    }

    /** 数据看板 */
    public StatsVO stats() {
        UserContext.requireAdmin();
        StatsVO vo = new StatsVO();
        LocalDate today = LocalDate.now();

        vo.setTodayCheckins(checkinMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStatus, 0)
                .ge(CheckinRecord::getCreatedAt, today.atStartOfDay())));
        vo.setTotalCheckins(checkinMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStatus, 0)));
        vo.setCatCount(catMapper.selectCount(new LambdaQueryWrapper<Cat>().eq(Cat::getStatus, 1)));
        long pendingCats = catMapper.selectCount(new LambdaQueryWrapper<Cat>().eq(Cat::getStatus, 0));
        long pendingRescues = rescueMapper.selectCount(new LambdaQueryWrapper<RescueReport>()
                .eq(RescueReport::getStatus, 0));
        vo.setPendingCount(pendingCats + pendingRescues);
        vo.setPointCount(pointMapper.selectCount(new LambdaQueryWrapper<FeedingPoint>()
                .eq(FeedingPoint::getStatus, 0)));
        vo.setUserCount(userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getStatus, 0)));

        // 近 7 天打卡趋势
        LocalDateTime weekAgo = today.minusDays(6).atStartOfDay();
        List<CheckinRecord> week = checkinMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStatus, 0)
                .ge(CheckinRecord::getCreatedAt, weekAgo)
                .select(CheckinRecord::getId, CheckinRecord::getCreatedAt));
        Map<LocalDate, Long> byDay = week.stream().collect(Collectors.groupingBy(
                r -> r.getCreatedAt().toLocalDate(), Collectors.counting()));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<StatsVO.TrendItem> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            StatsVO.TrendItem item = new StatsVO.TrendItem();
            item.setDate(d.format(fmt));
            item.setCount(byDay.getOrDefault(d, 0L));
            trend.add(item);
        }
        vo.setTrend(trend);
        return vo;
    }

    private Map<String, String> v(String value) {
        Map<String, String> m = new HashMap<>();
        m.put("value", value);
        return m;
    }
}
