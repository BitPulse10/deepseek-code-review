package org.dxr.learn.sdk;

import org.dxr.learn.sdk.domain.service.IReviewService;
import org.dxr.learn.sdk.domain.service.impl.DeepSeekReviewService;
import org.dxr.learn.sdk.domain.util.DeepSeekClient;
import org.dxr.learn.sdk.domain.util.GitRepository;
import org.dxr.learn.sdk.domain.util.ReviewResultFile;

import lombok.extern.slf4j.Slf4j;

/**
 * DeepSeek 代码评审工具入口。
 * <p>
 * 流程：取 diff → 跳过阈值判断 → 读取上一轮评审 → 调 DeepSeek 评审 → 结果落盘。
 */
@Slf4j
public class DeepSeekCodeReview {

    public static void main(String[] args) throws Exception {
        log.info("开始执行代码评审任务...");
        GitRepository git = new GitRepository();
        DeepSeekClient deepSeek = new DeepSeekClient();
        ReviewResultFile resultFile = new ReviewResultFile();

        IReviewService service = new DeepSeekReviewService(git, deepSeek, resultFile);

        service.exec(args.length > 0 ? args : new String[]{"HEAD~1", "HEAD"});
    }

}