package com.yiluren.controller;

import com.yiluren.common.Result;
import com.yiluren.entity.BizClaim;
import com.yiluren.entity.BizPost;
import com.yiluren.entity.SysUser;
import com.yiluren.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ClaimController {

    private final PostService postService;

    /** 失主提交答案（拾获者随后判定） */
    @PostMapping("/posts/{id}/claim")
    public Result<Map<String, Object>> claim(@PathVariable Long id,
                                             @RequestBody Map<String, String> body,
                                             @RequestAttribute("uid") Long uid) {
        return Result.ok(postService.claim(id, body.get("answer"), uid));
    }

    /** 拾获者查看某条招领收到的认领申请 */
    @GetMapping("/posts/{id}/claims")
    public Result<List<BizClaim>> claimsOfPost(@PathVariable Long id, @RequestAttribute("uid") Long uid) {
        return Result.ok(postService.claimsOfPost(id, uid));
    }

    /** 拾获者判定：通过 / 拒绝 */
    @PostMapping("/claims/{id}/judge")
    public Result<Map<String, Object>> judge(@PathVariable Long id,
                                             @RequestBody Map<String, Object> body,
                                             @RequestAttribute("uid") Long uid) {
        boolean pass = Boolean.TRUE.equals(body.get("pass")) || "true".equals(String.valueOf(body.get("pass")));
        return Result.ok(postService.judge(id, pass, uid));
    }

    @GetMapping("/my/claims")
    public Result<List<BizClaim>> myClaims(@RequestAttribute("uid") Long uid) {
        return Result.ok(postService.myClaims(uid));
    }

    @PostMapping("/claims/{id}/return")
    public Result<Void> returnItem(@PathVariable Long id, @RequestAttribute("uid") Long uid) {
        postService.returnClaim(id, uid);
        return Result.ok();
    }
}
