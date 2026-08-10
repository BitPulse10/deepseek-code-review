package org.dxr.learn.sdk.domain.service;

import org.dxr.learn.sdk.domain.util.DeepSeekClient;
import org.dxr.learn.sdk.domain.util.GitRepository;
import org.dxr.learn.sdk.domain.util.ReviewResultFile;

import lombok.extern.slf4j.Slf4j;

/**
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-07
 * 代码评审模板方法：固定评审流程骨架，变化点交由子类实现。
 * <p>流程：跳过阈值判断 → 拉取 diff → 读取上一轮 → 调 AI 评审 → 结果输出。</p>
 */

@Slf4j
public abstract class AbstractReviewService implements IReviewService {
    protected final GitRepository git;
    protected final DeepSeekClient deepSeek;
    protected final ReviewResultFile resultFile;

    protected AbstractReviewService(GitRepository git, DeepSeekClient deepSeek,
                                     ReviewResultFile resultFile) {
        this.git = git;
        this.deepSeek = deepSeek;
        this.resultFile = resultFile;
    }

    /** 流程骨架：final 防止子类篡改顺序。 */
    @Override
    public final void exec(String... refs) throws Exception {
        // 1. 跳过阈值判断
        if (git.countChangedLines(refs) < skipThreshold()) {
            String msg = "本次提交变更行数小于跳过阈值，不进行代码评审。";
            writeResult(msg);
            log.info(msg);
            return;
        }
        // 2. 拉取本次 diff
        String diff = git.getDiff(refs);
        // 3. 读取上一轮评审结果
        String previousReview = loadPreviousReview();
        // 4. 调用 AI 评审
        String reviewResult = deepSeek.review(diff, previousReview);
        log.info("代码评审结果：\n{}", reviewResult);
        // 5. 结果输出
        writeResult(reviewResult);
    }

    /** 变化点 1：跳过阈值来源。 */
    protected abstract int skipThreshold();

    /** 变化点 2：读取上一轮评审结果；没有则返回 null。 */
    protected abstract String loadPreviousReview() throws Exception;

    /** 变化点 3：输出评审结果（含跳过提示）。 */
    protected abstract void writeResult(String content) throws Exception;
}
