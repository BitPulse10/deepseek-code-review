package org.dxr.learn.sdk.domain.model;

import java.util.List;

import lombok.Data;

/**
 * DeepSeek 同步聊天补全（Chat Completion）响应模型
 *
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-05
 */

@Data
public class ChatCompletionSyncResponseDTO {
    /** 响应唯一标识 */
    private String id;
    /** 候选生成结果列表，通常包含一个或多个可选答案 */
    private List<Choice> choices;
    /** 创建时间（Unix 时间戳，秒） */
    private Long created;
    /** 实际使用的模型名称 */
    private String model;
    /** 系统指纹，标识服务端配置版本 */
    private String system_fingerprint;
    /** 响应对象类型，通常为 chat.completion */
    private String object;
    /** Token 使用量统计 */
    private Usage usage;


    /**
     * 单个候选生成结果
     */
    @Data
    public static class Choice{
        /** 结束原因，如 stop、length */
        private String finish_reason;
        /** 候选结果索引 */
        private Integer index;
        /** 助手回复的消息内容 */
        private Message message;
    }

    /**
     * 回复消息内容
     */
    @Data
    public static class Message{
        /** 消息内容 */
        private String content;
        /** 消息角色，通常为 assistant */
        private String role;
    }

    /**
     * Token 使用量统计信息
     */
    @Data
    public static class Usage{
        /** 生成的 Token 数量 */
        private Integer completion_tokens;
        /** 输入的 Token 数量 */
        private Integer prompt_tokens;
        /** 命中前缀缓存（prompt cache）的输入 Token 数量 */
        private Integer prompt_cache_hit_tokens;
        /** 未命中缓存、实际计算的输入 Token 数量 */
        private Integer prompt_cache_miss_tokens;
        /** Token 总消耗量 */
        private Integer total_tokens;
        /** 生成 Token 的细分统计 */
        private CompletionTokensDetails completion_tokens_details;
    }

    /**
     * 生成 Token 的细分统计
     */
    @Data
    public static class CompletionTokensDetails{
        /** 推理（思考）过程消耗的 Token 数量 */
        private Integer reasoning_tokens;
    }
}
