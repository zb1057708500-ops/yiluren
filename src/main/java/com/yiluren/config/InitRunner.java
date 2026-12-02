package com.yiluren.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yiluren.entity.BizPost;
import com.yiluren.mapper.BizPostMapper;
import com.yiluren.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 启动补偿：对尚未匹配的历史信息跑一次匹配，
 * 保证演示数据一打开就有线索可看。
 */
@Component
@RequiredArgsConstructor
public class InitRunner implements CommandLineRunner {

    private final BizPostMapper postMapper;
    private final PostService postService;

    @Override
    public void run(String... args) {
        var posts = postMapper.selectList(new LambdaQueryWrapper<BizPost>()
                .eq(BizPost::getStatus, 0)
                .isNotNull(BizPost::getCategory));
        int n = 0;
        for (BizPost p : posts) {
            try {
                if (!postService.runMatch(p.getId()).isEmpty()) n++;
            } catch (Exception ignored) {
            }
        }
        System.out.println("[初始化] 历史信息匹配完成，命中 " + n + " 条");
    }
}
