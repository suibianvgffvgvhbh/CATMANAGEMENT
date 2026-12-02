package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.service.CheckinService;
import com.campuscat.service.PointService;
import com.campuscat.vo.CheckinVO;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.PointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * 投喂点位接口（公开）
 */
@RestController
@RequestMapping("/api/v1/points")
@RequiredArgsConstructor
public class PointController {

    private final PointService pointService;
    private final CheckinService checkinService;

    /** 点位列表：?lat&lng&keyword&page&size */
    @GetMapping
    public Result<PageVO<PointVO>> list(@RequestParam(required = false) BigDecimal lat,
                                        @RequestParam(required = false) BigDecimal lng,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "1") Integer page,
                                        @RequestParam(defaultValue = "50") Integer size) {
        return Result.ok(pointService.list(lat, lng, keyword, page, Math.min(size, 100)));
    }

    /** 点位详情 + 近期动态 */
    @GetMapping("/{id}")
    public Result<PointVO> detail(@PathVariable Long id) {
        return Result.ok(pointService.detail(id));
    }

    /** 点位打卡动态 */
    @GetMapping("/{id}/checkins")
    public Result<PageVO<CheckinVO>> checkins(@PathVariable Long id,
                                              @RequestParam(defaultValue = "1") Integer page,
                                              @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(pointService.pointCheckins(id, page, Math.min(size, 50)));
    }
}
