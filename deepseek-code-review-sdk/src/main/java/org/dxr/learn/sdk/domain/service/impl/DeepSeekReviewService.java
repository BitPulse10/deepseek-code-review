package org.dxr.learn.sdk.domain.service.impl;

import org.apache.commons.lang3.StringUtils;
import org.dxr.learn.sdk.domain.util.DeepSeekClient;
import org.dxr.learn.sdk.domain.util.GitRepository;
import org.dxr.learn.sdk.domain.util.ReviewResultFile;
import org.dxr.learn.sdk.domain.service.AbstractReviewService;

/**
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-07
 */
public class DeepSeekReviewService extends AbstractReviewService {
    private static final int DEFAULT_SKIP_LINES = 0;   // 默认永不跳过，需显式开启

    public DeepSeekReviewService(GitRepository git, DeepSeekClient deepSeek,
                                  ReviewResultFile resultFile) {
        super(git, deepSeek, resultFile);
    }
    @Override
    protected int skipThreshold() {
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
    @Override
    protected String loadPreviousReview() throws Exception {
        return resultFile.readPrevious();
    }

    @Override
    protected void writeResult(String content) throws Exception {
        resultFile.write(content);
    }
}
