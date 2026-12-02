package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.*;
import com.campuscat.security.RequireAdmin;
import com.campuscat.service.*;
import com.campuscat.vo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端接口（全部需要管理员权限）
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final PointService pointService;
    private final CatService catService;
    private final RescueService rescueService;
    private final CheckinService checkinService;

    // ========== 审核中心 ==========

    /** 待审列表：?type=RESCUE|CAT&status=PENDING|PROCESSING */
    @RequireAdmin
    @GetMapping("/reviews")
    public Result<List<ReviewItemVO>> reviews(@RequestParam(required = false) String type,
                                              @RequestParam(defaultValue = "PENDING") String status) {
        return Result.ok(adminService.reviews(type, status));
    }

    /** 审核动作：targetType 1上报/2档案/3打卡，action APPROVE/REJECT/DELETE */
    @RequireAdmin
    @PostMapping("/reviews/{targetType}/{targetId}")
    public Result<Void> review(@PathVariable Integer targetType,
                               @PathVariable Long targetId,
                               @Validated @RequestBody ReviewActionDTO dto) {
        adminService.review(targetType, targetId, dto);
        return Result.ok();
    }

    /** 求助处理进展：1 处理中 / 2 已解决 */
    @RequireAdmin
    @PutMapping("/rescues/{id}/status")
    public Result<Void> updateRescueStatus(@PathVariable Long id,
                                           @Validated @RequestBody RescueStatusDTO dto) {
        adminService.updateRescueStatus(id, dto);
        return Result.ok();
    }

    /** 求助列表（管理端） */
    @RequireAdmin
    @GetMapping("/rescues")
    public Result<PageVO<RescueVO>> adminRescues(@RequestParam(required = false) Integer status,
                                                 @RequestParam(defaultValue = "1") Integer page,
                                                 @RequestParam(defaultValue = "20") Integer size) {
        return Result.ok(rescueService.adminList(status, page, Math.min(size, 50)));
    }

    // ========== 点位管理 ==========

    @RequireAdmin
    @GetMapping("/points")
    public Result<PageVO<PointVO>> adminPoints(@RequestParam(defaultValue = "1") Integer page,
                                               @RequestParam(defaultValue = "50") Integer size) {
        return Result.ok(pointService.adminList(page, Math.min(size, 100)));
    }

    @RequireAdmin
    @PostMapping("/points")
    public Result<Long> createPoint(@Validated @RequestBody PointSaveDTO dto) {
        return Result.ok(pointService.create(dto));
    }

    @RequireAdmin
    @PutMapping("/points/{id}")
    public Result<Void> updatePoint(@PathVariable Long id, @Validated @RequestBody PointSaveDTO dto) {
        pointService.update(id, dto);
        return Result.ok();
    }

    @RequireAdmin
    @DeleteMapping("/points/{id}")
    public Result<Void> offlinePoint(@PathVariable Long id) {
        pointService.offline(id);
        return Result.ok();
    }

    // ========== 猫咪管理 ==========

    @RequireAdmin
    @GetMapping("/cats")
    public Result<PageVO<CatVO>> adminCats(@RequestParam(required = false) Integer status,
                                           @RequestParam(defaultValue = "1") Integer page,
                                           @RequestParam(defaultValue = "20") Integer size) {
        return Result.ok(catService.adminList(status, page, Math.min(size, 50)));
    }

    @RequireAdmin
    @PutMapping("/cats/{id}/status")
    public Result<Void> setCatStatus(@PathVariable Long id, @Validated @RequestBody CatStatusDTO dto) {
        catService.adminSetStatus(id, dto.getStatus());
        return Result.ok();
    }

    // ========== 打卡管理 ==========

    @RequireAdmin
    @DeleteMapping("/checkins/{id}")
    public Result<Void> deleteCheckin(@PathVariable Long id) {
        checkinService.delete(id, true);
        return Result.ok();
    }

    // ========== 数据看板 ==========

    @RequireAdmin
    @GetMapping("/stats")
    public Result<StatsVO> stats() {
        return Result.ok(adminService.stats());
    }
}
