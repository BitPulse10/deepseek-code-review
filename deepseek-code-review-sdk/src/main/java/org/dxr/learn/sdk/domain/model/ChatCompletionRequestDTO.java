package org.dxr.learn.sdk.domain.model;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * DeepSeek 聊天补全（Chat Completion）请求模型
 *
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-05
 */

@Data
public class ChatCompletionRequestDTO {
    /**
     * 使用的模型名称，默认使用 DeepSeek V4 Flash 模型
     */
    private String model = Model.DEEPSEEK_V4_FLASH.getModel();
    /**
     * 对话消息列表，按顺序排列组成一段对话上下文
     */
    private List<Prompt> messages;
    /** 是否流式返回（SSE），由调用方按 REVIEW_STREAM 设置 */
    private boolean stream = false;


    /**
     * 对话消息条目，由角色与内容组成
     */
    @Data
    @AllArgsConstructor
    public static class Prompt {
        /**
         * 消息角色，如 system、user、assistant
         */
        private String role;
        /**
         * 消息的具体内容
         */
        private String content;
    }
}
