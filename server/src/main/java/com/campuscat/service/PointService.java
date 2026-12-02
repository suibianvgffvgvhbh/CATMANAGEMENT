package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campuscat.common.BizException;
import com.campuscat.dto.PointSaveDTO;
import com.campuscat.entity.CheckinRecord;
import com.campuscat.entity.FeedingPoint;
import com.campuscat.entity.User;
import com.campuscat.mapper.CheckinRecordMapper;
import com.campuscat.mapper.FeedingPointMapper;
import com.campuscat.mapper.UserMapper;
import com.campuscat.security.UserContext;
import com.campuscat.util.GeoUtil;
import com.campuscat.vo.CheckinVO;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.PointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 投喂点位服务
 */
@Service
@RequiredArgsConstructor
public class PointService {

    private final FeedingPointMapper pointMapper;
    private final CheckinRecordMapper checkinMapper;
    private final UserMapper userMapper;

    /**
     * 点位列表：有坐标时矩形粗筛 + 距离排序；无坐标时按 ID 排序
     */
    public PageVO<PointVO> list(BigDecimal lat, BigDecimal lng, String keyword, int page, int size) {
        LambdaQueryWrapper<FeedingPoint> qw = new LambdaQueryWrapper<FeedingPoint>()
                .eq(FeedingPoint::getStatus, 0);
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.and(w -> w.like(FeedingPoint::getName, keyword.trim())
                    .or().like(FeedingPoint::getDescription, keyword.trim()));
        }
        List<FeedingPoint> all = pointMapper.selectList(qw);

        // 今日打卡数统计
        Map<Long, Long> todayMap = todayCountMap();

        // 计算距离并转 VO
        Double userLat = lat == null ? null : lat.doubleValue();
        Double userLng = lng == null ? null : lng.doubleValue();
        List<PointVO> vos = all.stream().map(p -> toVO(p, userLat, userLng, todayMap)).collect(Collectors.toList());

        // 有坐标按距离排，无坐标按 ID 排
        if (userLat != null) {
            vos.sort(Comparator.comparing(PointVO::getDistance, Comparator.nullsLast(Integer::compareTo)));
        } else {
            vos.sort(Comparator.comparing(PointVO::getId));
        }

        // 内存分页（校园点位量级小）
        int from = Math.min((page - 1) * size, vos.size());
        int to = Math.min(from + size, vos.size());
        return new PageVO<>(vos.subList(from, to), (long) vos.size(), page, size);
    }

    /** 点位详情 + 近期打卡动态 */
    public PointVO detail(Long id) {
        FeedingPoint p = mustGet(id);
        PointVO vo = toVO(p, null, null, todayCountMap());

        List<CheckinRecord> records = checkinMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getPointId, id)
                .eq(CheckinRecord::getStatus, 0)
                .orderByDesc(CheckinRecord::getCreatedAt)
                .last("LIMIT 10"));
        vo.setRecentCheckins(records.stream().map(this::toCheckinVO).collect(Collectors.toList()));
        return vo;
    }

    /** 点位打卡动态（分页） */
    public PageVO<CheckinVO> pointCheckins(Long pointId, int page, int size) {
        mustGet(pointId);
        Page<CheckinRecord> p = checkinMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<CheckinRecord>()
                        .eq(CheckinRecord::getPointId, pointId)
                        .eq(CheckinRecord::getStatus, 0)
                        .orderByDesc(CheckinRecord::getCreatedAt));
        List<CheckinVO> list = p.getRecords().stream().map(this::toCheckinVO).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    // ========== 管理端 ==========

    public PageVO<PointVO> adminList(int page, int size) {
        Page<FeedingPoint> p = pointMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<FeedingPoint>().orderByDesc(FeedingPoint::getId));
        Map<Long, Long> todayMap = todayCountMap();
        List<PointVO> list = p.getRecords().stream()
                .map(x -> toVO(x, null, null, todayMap)).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    public Long create(PointSaveDTO dto) {
        User admin = UserContext.requireAdmin();
        FeedingPoint p = new FeedingPoint();
        p.setName(dto.getName().trim());
        p.setDescription(dto.getDescription());
        p.setLat(dto.getLat());
        p.setLng(dto.getLng());
        p.setCoverImg(dto.getCoverImg());
        p.setStatus(0);
        p.setCreatedBy(admin.getId());
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        pointMapper.insert(p);
        return p.getId();
    }

    public void update(Long id, PointSaveDTO dto) {
        UserContext.requireAdmin();
        FeedingPoint p = mustGet(id);
        p.setName(dto.getName().trim());
        p.setDescription(dto.getDescription());
        p.setLat(dto.getLat());
        p.setLng(dto.getLng());
        if (dto.getCoverImg() != null) p.setCoverImg(dto.getCoverImg());
        p.setUpdatedAt(LocalDateTime.now());
        pointMapper.updateById(p);
    }

    public void offline(Long id) {
        UserContext.requireAdmin();
        FeedingPoint p = mustGet(id);
        p.setStatus(1);
        p.setUpdatedAt(LocalDateTime.now());
        pointMapper.updateById(p);
    }

    public FeedingPoint mustGet(Long id) {
        FeedingPoint p = pointMapper.selectById(id);
        if (p == null) throw BizException.notFound("投喂点位");
        return p;
    }

    // ========== 内部工具 ==========

    private Map<Long, Long> todayCountMap() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        List<CheckinRecord> today = checkinMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStatus, 0)
                .ge(CheckinRecord::getCreatedAt, todayStart)
                .select(CheckinRecord::getId, CheckinRecord::getPointId));
        return today.stream().collect(Collectors.groupingBy(CheckinRecord::getPointId, Collectors.counting()));
    }

    private PointVO toVO(FeedingPoint p, Double userLat, Double userLng, Map<Long, Long> todayMap) {
        PointVO vo = new PointVO();
        vo.setId(p.getId());
        vo.setName(p.getName());
        vo.setDescription(p.getDescription());
        vo.setCoverImg(p.getCoverImg());
        vo.setLat(p.getLat());
        vo.setLng(p.getLng());
        vo.setStatus(p.getStatus());
        if (userLat != null && userLng != null) {
            int d = GeoUtil.haversineMeters(userLat, userLng, p.getLat().doubleValue(), p.getLng().doubleValue());
            vo.setDistance(d);
            vo.setDistanceText(GeoUtil.distanceText(d));
        }
        vo.setTodayCount(todayMap.getOrDefault(p.getId(), 0L).intValue());
        return vo;
    }

    private CheckinVO toCheckinVO(CheckinRecord r) {
        CheckinVO vo = new CheckinVO();
        vo.setId(r.getId());
        vo.setPointId(r.getPointId());
        vo.setUserId(r.getUserId());
        vo.setImages(com.campuscat.common.JsonUtil.toList(r.getImages()));
        vo.setNote(r.getNote());
        vo.setDistance(r.getDistance());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setTimeText(com.campuscat.util.TextUtil.timeText(r.getCreatedAt()));
        User u = userMapper.selectById(r.getUserId());
        if (u != null) {
            vo.setUserNickname(u.getNickname());
            vo.setUserAvatar(u.getAvatar());
        }
        return vo;
    }
}
