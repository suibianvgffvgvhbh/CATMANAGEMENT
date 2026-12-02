package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campuscat.common.BizException;
import com.campuscat.common.JsonUtil;
import com.campuscat.config.WxService;
import com.campuscat.dto.CheckinCreateDTO;
import com.campuscat.entity.CheckinRecord;
import com.campuscat.entity.FeedingPoint;
import com.campuscat.entity.User;
import com.campuscat.mapper.CheckinRecordMapper;
import com.campuscat.mapper.FeedingPointMapper;
import com.campuscat.mapper.UserMapper;
import com.campuscat.security.UserContext;
import com.campuscat.util.GeoUtil;
import com.campuscat.util.TextUtil;
import com.campuscat.vo.CheckinVO;
import com.campuscat.vo.PageVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 投喂打卡服务：距离防作弊 + 内容安全 + 防重复提交
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinService {

    private final CheckinRecordMapper checkinMapper;
    private final FeedingPointMapper pointMapper;
    private final UserMapper userMapper;
    private final WxService wxService;

    @Value("${app.checkin-max-distance}")
    private int maxDistance;

    @Transactional
    public Long create(CheckinCreateDTO dto) {
        User user = UserContext.require();
        if (user.getStatus() != null && user.getStatus() == 1) throw BizException.forbidden("账号已被禁用");

        FeedingPoint point = pointMapper.selectById(dto.getPointId());
        if (point == null) throw BizException.notFound("投喂点位");
        if (point.getStatus() != 0) throw BizException.pointOffline();

        // 1. 距离防作弊（信任边界在服务端）
        int distance = GeoUtil.haversineMeters(
                dto.getLat().doubleValue(), dto.getLng().doubleValue(),
                point.getLat().doubleValue(), point.getLng().doubleValue());
        if (distance > maxDistance) throw BizException.tooFar();

        // 2. 文本内容安全
        if (dto.getNote() != null && !dto.getNote().trim().isEmpty()) {
            if (!wxService.msgSecCheck(dto.getNote(), null)) throw BizException.contentRisk();
        }

        // 3. 30 秒防重复提交（幂等）
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(30);
        Long recent = checkinMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getUserId, user.getId())
                .eq(CheckinRecord::getPointId, dto.getPointId())
                .eq(CheckinRecord::getStatus, 0)
                .ge(CheckinRecord::getCreatedAt, threshold));
        if (recent != null && recent > 0) throw BizException.tooFrequent();

        CheckinRecord record = new CheckinRecord();
        record.setPointId(point.getId());
        record.setUserId(user.getId());
        record.setImages(JsonUtil.toJson(dto.getImages()));
        record.setNote(dto.getNote());
        record.setLat(dto.getLat());
        record.setLng(dto.getLng());
        record.setDistance(distance);
        record.setStatus(0);
        record.setCreatedAt(LocalDateTime.now());
        checkinMapper.insert(record);
        log.info("打卡成功: user={}, point={}, distance={}m", user.getId(), point.getId(), distance);
        return record.getId();
    }

    /** 我的打卡历史 */
    public PageVO<CheckinVO> my(int page, int size) {
        User user = UserContext.require();
        Page<CheckinRecord> p = checkinMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<CheckinRecord>()
                        .eq(CheckinRecord::getUserId, user.getId())
                        .in(CheckinRecord::getStatus, 0, 1)
                        .orderByDesc(CheckinRecord::getCreatedAt));
        List<CheckinVO> list = p.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return new PageVO<>(list, p.getTotal(), page, size);
    }

    /** 删除：本人可删（软删），管理员可删违规 */
    public void delete(Long id, boolean byAdmin) {
        User user = byAdmin ? UserContext.requireAdmin() : UserContext.require();
        CheckinRecord r = checkinMapper.selectById(id);
        if (r == null) throw BizException.notFound("打卡记录");
        if (!byAdmin && !r.getUserId().equals(user.getId())) throw BizException.forbidden("只能删除自己的打卡记录");
        r.setStatus(byAdmin ? 2 : 1);
        checkinMapper.updateById(r);
    }

    public CheckinVO toVO(CheckinRecord r) {
        CheckinVO vo = new CheckinVO();
        vo.setId(r.getId());
        vo.setPointId(r.getPointId());
        vo.setUserId(r.getUserId());
        vo.setImages(JsonUtil.toList(r.getImages()));
        vo.setNote(r.getNote());
        vo.setDistance(r.getDistance());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setTimeText(TextUtil.fmt(r.getCreatedAt()));
        FeedingPoint point = pointMapper.selectById(r.getPointId());
        vo.setPointName(point == null ? "未知点位" : point.getName());
        User u = userMapper.selectById(r.getUserId());
        if (u != null) {
            vo.setUserNickname(u.getNickname());
            vo.setUserAvatar(u.getAvatar());
        }
        return vo;
    }
}
