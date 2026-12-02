package com.yiluren.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yiluren.common.BizException;
import com.yiluren.entity.*;
import com.yiluren.mapper.*;
import com.yiluren.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostService {

    private final BizPostMapper postMapper;
    private final BizMatchMapper matchMapper;
    private final BizClaimMapper claimMapper;
    private final SysNoticeMapper noticeMapper;
    private final SysUserMapper userMapper;

    // ------------------------------------------------------------ 列表
    public List<BizPost> list(Integer type, String category, String keyword, String status) {
        LambdaQueryWrapper<BizPost> q = new LambdaQueryWrapper<>();
        if (type != null) q.eq(BizPost::getType, type);
        if (category != null && !category.isBlank()) q.eq(BizPost::getCategory, category);
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(BizPost::getTitle, keyword)
                    .or().like(BizPost::getDescription, keyword)
                    .or().like(BizPost::getLostPlace, keyword));
        }
        if (status != null && !status.isBlank()) q.eq(BizPost::getStatus, Integer.parseInt(status));
        else q.ne(BizPost::getStatus, 4);
        q.orderByDesc(BizPost::getCreateTime);
        List<BizPost> list = postMapper.selectList(q);
        fillOwner(list);
        return list;
    }

    /** 管理端：全部信息（含已核销、已下架） */
    public List<BizPost> adminList(String status, String keyword) {
        LambdaQueryWrapper<BizPost> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) q.eq(BizPost::getStatus, Integer.parseInt(status));
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(BizPost::getTitle, keyword)
                    .or().like(BizPost::getDescription, keyword)
                    .or().like(BizPost::getLostPlace, keyword));
        }
        q.orderByDesc(BizPost::getCreateTime);
        List<BizPost> list = postMapper.selectList(q);
        fillOwner(list);
        return list;
    }

    private void fillOwner(List<BizPost> list) {
        if (list.isEmpty()) return;
        Set<Long> ids = list.stream().map(BizPost::getUserId).collect(Collectors.toSet());
        Map<Long, String> names = userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getNickname));
        list.forEach(p -> p.setOwnerName(names.getOrDefault(p.getUserId(), "匿名")));
    }

    public BizPost detail(Long id) {
        BizPost p = postMapper.selectById(id);
        if (p == null) throw new BizException("信息不存在");
        fillOwner(List.of(p));
        return p;
    }

    // ------------------------------------------------------------ 发布
    @Transactional
    public Map<String, Object> publish(BizPost form, Long uid) {
        String text = (form.getTitle() == null ? "" : form.getTitle()) + " " + (form.getDescription() == null ? "" : form.getDescription());
        if (text.trim().length() < 4) throw new BizException("请至少填写标题或描述");

        if (form.getCategory() == null || form.getCategory().isBlank()) form.setCategory(MatchService.guessCategory(text));
        if (form.getColor() == null || form.getColor().isBlank()) form.setColor(MatchService.guessColor(text));
        if (form.getTags() == null || form.getTags().isBlank()) form.setTags(MatchService.extractTags(text));
        if (form.getTitle() == null || form.getTitle().isBlank()) form.setTitle(head(form.getDescription(), 20));
        if (form.getLostTime() == null) form.setLostTime(LocalDateTime.now());

        form.setId(null);
        form.setUserId(uid);
        form.setStatus(0);
        form.setMatchCount(0);
        // 只有招领（拾获者发布）才需要设置验证问题；失物不需要答案
        if (form.getType() != 2) {
            form.setSecretQ("");
        }
        form.setSecretHash("");   // 不再保存标准答案

        postMapper.insert(form);

        List<BizMatch> ms = runMatch(form.getId());
        Map<String, Object> out = new HashMap<>();
        out.put("post", detail(form.getId()));
        out.put("matches", ms);
        Map<String, Object> ex = new HashMap<>();
        ex.put("category", form.getCategory());
        ex.put("color", form.getColor());
        ex.put("tags", MatchService.splitTags(form.getTags()));
        out.put("extracted", ex);
        return out;
    }

    private String head(String s, int n) {
        if (s == null) return "未命名";
        List<String> cs = new ArrayList<>();
        s.codePoints().forEach(cp -> cs.add(new String(Character.toChars(cp))));
        return String.join("", cs.subList(0, Math.min(n, cs.size())));
    }

    // ------------------------------------------------------------ 匹配
    @Transactional
    public List<BizMatch> runMatch(Long postId) {
        BizPost src = postMapper.selectById(postId);
        if (src == null) return List.of();

        LambdaQueryWrapper<BizPost> q = new LambdaQueryWrapper<>();
        q.ne(BizPost::getType, src.getType())
                .eq(BizPost::getCategory, src.getCategory())
                .in(BizPost::getStatus, 0, 1, 2)
                .ne(BizPost::getId, src.getId());
        List<BizPost> cands = postMapper.selectList(q);

        LocalDateTime base = src.getLostTime() == null ? src.getCreateTime() : src.getLostTime();
        List<MatchService.Score> scores = new ArrayList<>();
        List<BizPost> kept = new ArrayList<>();
        for (BizPost c : cands) {
            LocalDateTime ct = c.getLostTime() == null ? c.getCreateTime() : c.getLostTime();
            if (Math.abs(Duration.between(base, ct).toDays()) > 30) continue;
            MatchService.Score s = MatchService.score(src, c);
            if (s.total() < MatchService.MIN_SCORE) continue;
            kept.add(c);
            scores.add(s);
        }
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < kept.size(); i++) idx.add(i);
        idx.sort((a, b) -> Double.compare(scores.get(b).total(), scores.get(a).total()));
        if (idx.size() > 20) idx = idx.subList(0, 20);

        for (int i : idx) {
            BizPost c = kept.get(i);
            MatchService.Score s = scores.get(i);
            BizMatch exist = matchMapper.selectOne(new LambdaQueryWrapper<BizMatch>()
                    .eq(BizMatch::getPostId, postId).eq(BizMatch::getCandidateId, c.getId()));
            BizMatch m = exist == null ? new BizMatch() : exist;
            m.setPostId(postId);
            m.setCandidateId(c.getId());
            m.setTextScore(round(s.text()));
            m.setTagScore(round(s.tag()));
            m.setCtxScore(round(s.ctx()));
            m.setScore(round(s.total()));
            m.setReason(s.reason());
            if (exist == null) {
                m.setAction(0);
                matchMapper.insert(m);
            } else {
                matchMapper.updateById(m);
            }
        }

        List<BizMatch> top = matches(postId);
        if (!top.isEmpty()) {
            src.setMatchCount(top.size());
            if (src.getStatus() == 0) src.setStatus(1);
            postMapper.updateById(src);
            notice(src.getUserId(), "match", "你的信息「" + src.getTitle() + "」匹配到 " + top.size() + " 条线索");
        }
        return top;
    }

    private double round(double v) {
        return Math.round(v * 10000) / 10000.0;
    }

    public List<BizMatch> matches(Long postId) {
        List<BizMatch> list = matchMapper.selectList(new LambdaQueryWrapper<BizMatch>()
                .eq(BizMatch::getPostId, postId)
                .ne(BizMatch::getAction, 2)
                .orderByDesc(BizMatch::getScore));
        if (list.isEmpty()) return list;
        Set<Long> ids = list.stream().map(BizMatch::getCandidateId).collect(Collectors.toSet());
        Map<Long, BizPost> map = postMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(BizPost::getId, p -> p));
        for (BizMatch m : list) {
            BizPost c = map.get(m.getCandidateId());
            if (c != null) {
                m.setCandidateTitle(c.getTitle());
                m.setCandidatePlace(c.getLostPlace());
                m.setCandidateType(c.getType());
            }
        }
        return list;
    }

    public void matchAction(Long matchId, Integer action) {
        BizMatch m = matchMapper.selectById(matchId);
        if (m == null) throw new BizException("匹配记录不存在");
        m.setAction(action);
        matchMapper.updateById(m);
    }

    // ------------------------------------------------------------ 认领：失主作答
    @Transactional
    public Map<String, Object> claim(Long postId, String answer, Long uid) {
        BizPost p = postMapper.selectById(postId);
        if (p == null) throw new BizException("信息不存在");
        if (p.getUserId().equals(uid)) throw new BizException("不能认领自己发布的信息");
        if (p.getType() != 2) throw new BizException("只能认领招领信息（拾获者发布的）");
        if (p.getSecretQ() == null || p.getSecretQ().isBlank()) throw new BizException("该信息未设置验证问题");
        if (answer == null || answer.trim().isEmpty()) throw new BizException("请填写你的答案");

        BizClaim c = claimMapper.selectOne(new LambdaQueryWrapper<BizClaim>()
                .eq(BizClaim::getPostId, postId).eq(BizClaim::getClaimantId, uid));
        if (c != null && c.getStatus() == 1) {
            return Map.of("submitted", false, "already", true);
        }
        if (c == null) {
            c = new BizClaim();
            c.setPostId(postId);
            c.setClaimantId(uid);
            c.setTryCount(0);
            claimMapper.insert(c);
        }
        c.setAnswer(answer.trim());
        c.setStatus(0);
        c.setAnswerTime(LocalDateTime.now());
        claimMapper.updateById(c);

        SysUser owner = userMapper.selectById(p.getUserId());
        SysUser me = userMapper.selectById(uid);
        notice(p.getUserId(), "claim",
                (me == null ? "有人" : me.getNickname()) + " 申请认领「" + p.getTitle() + "」，请尽快确认是否为本人");

        Map<String, Object> m = new HashMap<>();
        m.put("submitted", true);
        m.put("claimId", c.getId());
        m.put("ownerName", owner == null ? "" : owner.getNickname());
        return m;
    }

    /** 拾获者判定：通过 / 拒绝 */
    @Transactional
    public Map<String, Object> judge(Long claimId, boolean pass, Long uid) {
        BizClaim c = claimMapper.selectById(claimId);
        if (c == null) throw new BizException("认领申请不存在");
        BizPost p = postMapper.selectById(c.getPostId());
        if (p == null) throw new BizException("信息不存在");
        if (!p.getUserId().equals(uid)) throw new BizException(403, "只有发布者可以确认");
        if (c.getStatus() == 3) throw new BizException("该认领已完成");

        c.setStatus(pass ? 1 : 2);
        c.setJudgeTime(LocalDateTime.now());
        claimMapper.updateById(c);

        if (pass) {
            if (p.getStatus() <= 2) {
                p.setStatus(2);
                postMapper.updateById(p);
            }
            SysUser owner = userMapper.selectById(p.getUserId());
            notice(c.getClaimantId(), "claim", "你的认领已被确认，联系方式："
                    + (owner == null ? "" : owner.getNickname() + "（" + owner.getStudentNo() + "）"));
        } else {
            notice(c.getClaimantId(), "claim", "「" + p.getTitle() + "」的认领未被通过，如信息有误可重新作答");
        }
        Map<String, Object> m = new HashMap<>();
        m.put("id", c.getId());
        m.put("status", c.getStatus());
        return m;
    }

    /** 拾获者查看某条信息收到的认领申请 */
    public List<BizClaim> claimsOfPost(Long postId, Long uid) {
        BizPost p = postMapper.selectById(postId);
        if (p == null) return List.of();
        if (!p.getUserId().equals(uid)) return List.of();
        List<BizClaim> list = claimMapper.selectList(new LambdaQueryWrapper<BizClaim>()
                .eq(BizClaim::getPostId, postId).orderByDesc(BizClaim::getAnswerTime));
        for (BizClaim c : list) {
            SysUser u = userMapper.selectById(c.getClaimantId());
            if (u != null) c.setClaimantName(u.getNickname() + "（" + u.getStudentNo() + "）");
            c.setQuestion(p.getSecretQ());
        }
        return list;
    }

    public String contactOf(Long userId) {
        SysUser u = userMapper.selectById(userId);
        return u == null ? "" : u.getNickname() + "（" + (u.getStudentNo() == null ? "-" : u.getStudentNo()) + "）";
    }

    /** 是否已有被通过的认领 */
    public boolean hasApprovedClaim(Long postId, Long uid) {
        return claimMapper.selectCount(new LambdaQueryWrapper<BizClaim>()
                .eq(BizClaim::getPostId, postId)
                .eq(BizClaim::getClaimantId, uid)
                .in(BizClaim::getStatus, 1, 3)) > 0;
    }

    /** 当前用户对某条信息的认领申请 */
    public BizClaim myClaimOf(Long postId, Long uid) {
        return claimMapper.selectOne(new LambdaQueryWrapper<BizClaim>()
                .eq(BizClaim::getPostId, postId).eq(BizClaim::getClaimantId, uid));
    }

    public List<BizClaim> myClaims(Long uid) {
        List<BizClaim> list = claimMapper.selectList(new LambdaQueryWrapper<BizClaim>()
                .eq(BizClaim::getClaimantId, uid).orderByDesc(BizClaim::getCreateTime));
        for (BizClaim c : list) {
            BizPost p = postMapper.selectById(c.getPostId());
            if (p != null) {
                c.setPostTitle(p.getTitle());
                c.setPostPlace(p.getLostPlace());
                c.setQuestion(p.getSecretQ());
                if (c.getStatus() == 1 || c.getStatus() == 3) {
                    SysUser owner = userMapper.selectById(p.getUserId());
                    if (owner != null) c.setClaimantName(owner.getNickname() + "（" + owner.getStudentNo() + "）");
                }
            }
        }
        return list;
    }

    @Transactional
    public void returnClaim(Long claimId, Long uid) {
        BizClaim c = claimMapper.selectById(claimId);
        if (c == null) throw new BizException("认领单不存在");
        c.setStatus(3);
        c.setFinishTime(LocalDateTime.now());
        claimMapper.updateById(c);
        BizPost p = postMapper.selectById(c.getPostId());
        if (p != null) {
            p.setStatus(3);
            postMapper.updateById(p);
        }
        notice(c.getClaimantId(), "done", "物品已确认归还，感谢使用引路人");
    }

    // ------------------------------------------------------------ 核销
    @Transactional
    public BizPost verify(Long postId, SysUser me) {
        BizPost p = postMapper.selectById(postId);
        if (p == null) throw new BizException("信息不存在");
        if (!"admin".equals(me.getRole()) && !p.getUserId().equals(me.getId())) {
            throw new BizException(403, "只有发布者本人可以核销这条信息");
        }
        if (p.getStatus() == 3) throw new BizException("该信息已经核销过了");
        if (p.getStatus() == 4) throw new BizException("该信息已被下架，无法核销");
        p.setStatus(3);
        p.setVerifyTime(LocalDateTime.now());
        p.setVerifyBy(me.getId());
        postMapper.updateById(p);
        notice(p.getUserId(), "done", "「" + p.getTitle() + "」已核销，状态更新为已完成");
        return detail(postId);
    }

    // ------------------------------------------------------------ 通知 / 看板
    public void notice(Long uid, String type, String content) {
        SysNotice n = new SysNotice();
        n.setUserId(uid);
        n.setType(type);
        n.setContent(content);
        n.setIsRead(0);
        noticeMapper.insert(n);
    }

    public List<SysNotice> notices(Long uid) {
        List<SysNotice> list = noticeMapper.selectList(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid).orderByDesc(SysNotice::getCreateTime));
        list.forEach(n -> {
            if (n.getIsRead() == 0) {
                n.setIsRead(1);
                noticeMapper.updateById(n);
            }
        });
        return list;
    }

    public Map<String, Object> dashboard() {
        List<BizPost> all = postMapper.selectList(null);
        List<BizClaim> claims = claimMapper.selectList(null);
        Map<String, Object> m = new HashMap<>();
        m.put("total", all.size());
        m.put("lost", all.stream().filter(p -> p.getType() == 1).count());
        m.put("found", all.stream().filter(p -> p.getType() == 2).count());
        m.put("done", all.stream().filter(p -> p.getStatus() == 3).count());
        m.put("matched", all.stream().filter(p -> p.getMatchCount() != null && p.getMatchCount() > 0).count());
        long passed = claims.stream().filter(c -> c.getStatus() == 1 || c.getStatus() == 3).count();
        m.put("claimRate", claims.isEmpty() ? 0 : Math.round(passed * 100.0 / claims.size()));
        m.put("pendingClaims", claims.stream().filter(c -> c.getStatus() == 0).count());
        m.put("byCategory", all.stream().collect(Collectors.groupingBy(BizPost::getCategory, Collectors.counting())));
        m.put("byPlace", all.stream().filter(p -> p.getLostPlace() != null && !p.getLostPlace().isBlank())
                .collect(Collectors.groupingBy(BizPost::getLostPlace, Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(6)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new)));
        m.put("recent", all.stream().sorted(Comparator.comparing(BizPost::getCreateTime).reversed())
                .limit(8).collect(Collectors.toList()));
        return m;
    }

    public List<BizPost> myPosts(Long uid) {
        List<BizPost> list = postMapper.selectList(new LambdaQueryWrapper<BizPost>()
                .eq(BizPost::getUserId, uid).orderByDesc(BizPost::getCreateTime));
        fillOwner(list);
        return list;
    }

    /** 管理端下架 */
    public void takedown(Long id) {
        BizPost p = postMapper.selectById(id);
        if (p == null) throw new BizException("信息不存在");
        p.setStatus(4);
        postMapper.updateById(p);
    }
}
