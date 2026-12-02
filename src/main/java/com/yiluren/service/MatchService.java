package com.yiluren.service;

import com.yiluren.entity.BizPost;

import java.time.Duration;
import java.util.*;

/**
 * 三段式匹配引擎的核心算法（粗筛在 PostService 中完成）
 * 文本相似度 0.45 + 标签相似度 0.35 + 时空接近度 0.20
 */
public class MatchService {

    public static final double W_TEXT = 0.45;
    public static final double W_TAG = 0.35;
    public static final double W_CTX = 0.20;
    public static final double MIN_SCORE = 0.32;

    public record Score(double text, double tag, double ctx, double total, String reason) {}

    private static final String[] COLORS = {"红", "橙", "黄", "绿", "青", "蓝", "紫", "黑", "白", "灰", "银", "金", "粉", "棕", "褐", "透明"};
    private static final Set<String> DARK = Set.of("黑", "深色", "深蓝", "深灰", "棕", "褐");
    private static final String[] NOUNS = {"保温杯", "水杯", "杯子", "水壶", "雨伞", "伞", "校园卡", "一卡通", "耳机", "充电盒",
            "教材", "课本", "书", "充电宝", "移动电源", "钥匙", "钱包", "眼镜", "手表", "书包", "卡套", "贴纸", "划痕",
            "挂件", "木质", "不锈钢", "校徽"};
    private static final String[][] FAMILY = {
            {"保温杯|水杯|杯子|水壶", "杯"}, {"雨伞|伞", "伞"}, {"校园卡|一卡通|饭卡|水卡|学生证", "卡"},
            {"耳机|充电盒|耳塞", "耳机"}, {"教材|课本|书|习题", "书"}, {"充电宝|移动电源", "充电宝"},
            {"钥匙", "钥匙"}, {"手机|电脑|平板", "数码"}, {"钱包|卡包", "钱包"}, {"眼镜|墨镜", "眼镜"},
            {"书包|双肩包|背包", "包"}
    };

    // ------------------------------------------------------------ 文本
    private static List<String> chars(String s) {
        List<String> out = new ArrayList<>();
        s.codePoints().forEach(cp -> out.add(new String(Character.toChars(cp))));
        return out;
    }

    private static Map<String, Integer> bigrams(String s) {
        List<String> cs = chars(s);
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i + 1 < cs.size(); i++) {
            m.merge(cs.get(i) + cs.get(i + 1), 1, Integer::sum);
        }
        return m;
    }

    private static double cosine(Map<String, Integer> a, Map<String, Integer> b) {
        double dot = 0, na = 0, nb = 0;
        for (var e : a.entrySet()) {
            na += e.getValue() * e.getValue();
            Integer v = b.get(e.getKey());
            if (v != null) dot += e.getValue() * v;
        }
        for (int v : b.values()) nb += v * v;
        if (na == 0 || nb == 0) return 0;
        return dot / Math.sqrt(na * nb);
    }

    // ------------------------------------------------------------ 标签
    public static List<String> splitTags(String s) {
        if (s == null || s.isBlank()) return List.of();
        return Arrays.stream(s.split("[,，]")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    private static double jaccard(Collection<String> a, Collection<String> b) {
        Set<String> A = new HashSet<>(a), B = new HashSet<>(b);
        if (A.isEmpty() || B.isEmpty()) return 0;
        int inter = 0;
        for (String x : A) if (B.contains(x)) inter++;
        return (double) inter / (A.size() + B.size() - inter);
    }

    public static double colorScore(String a, String b) {
        if (a == null || a.isEmpty() || b == null || b.isEmpty()) return 0.5;
        if (a.equals(b)) return 1.0;
        if (DARK.contains(a) && DARK.contains(b)) return 0.7;
        if (a.contains(b) || b.contains(a)) return 0.8;
        return 0;
    }

    private static Set<String> families(List<String> tags) {
        String s = String.join(" ", tags);
        Set<String> out = new HashSet<>();
        for (String[] f : FAMILY) {
            if (s.matches(".*(" + f[0] + ").*")) out.add(f[1]);
        }
        return out;
    }

    private static double familyScore(List<String> a, List<String> b) {
        Set<String> A = families(a), B = families(b);
        if (A.isEmpty() || B.isEmpty()) return 0.4;
        int inter = 0;
        for (String x : A) if (B.contains(x)) inter++;
        if (inter == 0) return 0;
        return inter == Math.max(A.size(), B.size()) ? 1.0 : 0.7;
    }

    // ------------------------------------------------------------ 规则抽取
    public static String extractTags(String text) {
        String t = text == null ? "" : text.replace("图书馆", "馆");
        StringBuilder sb = new StringBuilder();
        boolean hasCup = t.contains("保温杯");
        for (String w : NOUNS) {
            if (!t.contains(w)) continue;
            if (hasCup && (w.equals("水杯") || w.equals("杯子"))) continue;
            if (sb.length() > 0) sb.append(",");
            sb.append(w);
        }
        return sb.toString();
    }

    public static String guessColor(String text) {
        String t = text == null ? "" : text;
        for (String c : COLORS) if (t.contains(c)) return c;
        return "";
    }

    public static String guessCategory(String text) {
        String t = text == null ? "" : text.replace("图书馆", "馆");
        if (t.matches(".*(校园卡|学生证|身份证|一卡通|饭卡|水卡).*")) return "证件";
        if (t.matches(".*(耳机|手机|电脑|充电宝|充电器|平板).*")) return "电子";
        if (t.matches(".*(教材|课本|笔记|习题).*")) return "书籍";
        if (t.matches(".*(伞|杯|钥匙|钱包|眼镜|外套|书包).*")) return "生活";
        return "其他";
    }

    // ------------------------------------------------------------ 打分
    public static Score score(BizPost a, BizPost b) {
        Map<String, Integer> ta = bigrams(a.getTitle() + " " + a.getDescription());
        Map<String, Integer> tb = bigrams(b.getTitle() + " " + b.getDescription());
        double text = cosine(ta, tb);

        List<String> ga = splitTags(a.getTags()), gb = splitTags(b.getTags());
        double tag = 0.45 * familyScore(ga, gb) + 0.25 * jaccard(ga, gb) + 0.30 * colorScore(a.getColor(), b.getColor());

        double place = jaccard(chars(nz(a.getLostPlace())), chars(nz(b.getLostPlace())));
        double days = Math.abs(Duration.between(
                a.getLostTime() == null ? a.getCreateTime() : a.getLostTime(),
                b.getLostTime() == null ? b.getCreateTime() : b.getLostTime()).toHours()) / 24.0;
        double time = Math.max(0, 1 - days / 30.0);
        double ctx = 0.6 * place + 0.4 * time;

        double total = W_TEXT * text + W_TAG * tag + W_CTX * ctx;
        return new Score(text, tag, ctx, total, buildReason(a, b, days));
    }

    private static String buildReason(BizPost a, BizPost b, double days) {
        List<String> bits = new ArrayList<>();
        List<String> ga = splitTags(a.getTags()), gb = splitTags(b.getTags());
        List<String> shared = new ArrayList<>();
        for (String x : ga) if (gb.contains(x)) shared.add(x);
        if (!shared.isEmpty()) {
            bits.add("同为" + String.join("、", shared.subList(0, Math.min(2, shared.size()))));
        }
        if (a.getColor() != null && !a.getColor().isEmpty() && b.getColor() != null && !b.getColor().isEmpty()) {
            double c = colorScore(a.getColor(), b.getColor());
            if (c >= 0.99) bits.add("颜色都是" + a.getColor());
            else if (c >= 0.7) bits.add("颜色接近（" + a.getColor() + "/" + b.getColor() + "）");
        }
        if (a.getLostPlace() != null && a.getLostPlace().equals(b.getLostPlace())) {
            bits.add("地点相同：" + a.getLostPlace());
        }
        if (days <= 1) {
            bits.add("时间相差 " + Math.max(1, Math.round(days * 24)) + " 小时");
        }
        if (bits.isEmpty()) bits.add("描述相似度较高");
        return String.join("，", bits);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
