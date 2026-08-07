package org.dxr.learn.sdk.domain.service;

/**
 * 代码评审服务接口
 *<p>流程骨架见 {@link AbstractReviewService}，这里只定义入口。</p>
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-07
 */
public interface IReviewService {
    void exec(String... refs) throws Exception;
}
