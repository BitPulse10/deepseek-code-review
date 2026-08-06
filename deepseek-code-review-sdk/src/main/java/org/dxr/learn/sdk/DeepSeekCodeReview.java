package org.dxr.learn.sdk;

import org.apache.commons.lang3.StringUtils;

import lombok.extern.slf4j.Slf4j;

/**
 * DeepSeek 代码评审工具入口。
 * <p>
 * 流程：取 diff → 跳过阈值判断 → 读取上一轮评审 → 调 DeepSeek 评审 → 结果落盘。
 */
@Slf4j
public class DeepSeekCodeReview {

    private static final int DEFAULT_SKIP_LINES = 0;   // 默认永不跳过，需显式开启

    public static void main(String[] args) throws Exception {
        System.out.println("DeepSeekCodeReview开始执行！");

        GitRepository git = new GitRepository();
        DeepSeekClient deepSeek = new DeepSeekClient();
        ReviewResultFile resultFile = new ReviewResultFile();

        String[] refs = args.length > 0 ? args : new String[]{"HEAD~1", "HEAD"};

        if (git.countChangedLines(refs) < parseSkipThreshold()) {
            String msg = "本次提交变更行数小于跳过阈值，不进行代码评审。";
            resultFile.write(msg);
            log.info(msg);
            return;
        }

        String diff = git.getDiff(refs);

        String previousReview = resultFile.readPrevious();
        String reviewResult = deepSeek.review(diff, previousReview);
        log.info("代码评审结果：\n{}", reviewResult);
        resultFile.write(reviewResult);
    }

    private static int parseSkipThreshold() {
        String v = System.getenv("REVIEW_SKIP_LINES");
        if (StringUtils.isBlank(v)) {
            return DEFAULT_SKIP_LINES;
        }
        try {
            return Math.max(0, Integer.parseInt(v));
        } catch (NumberFormatException e) {
            return DEFAULT_SKIP_LINES;
        }
    }
}