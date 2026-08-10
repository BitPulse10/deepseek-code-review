package org.dxr.learn.sdk.domain.model;

import java.util.List;

import lombok.Data;

/**
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-10
 */
@Data
public class ChatCompletionStreamChunkDTO {

    private String id;
    private List<Choice> choices;
    private Long created;
    private String model;
    private String system_fingerprint;
    private String object;

    @Data
    public static class Choice {
         private Delta delta;
         private String finish_reason;
         private Integer index;
    }

    @Data
    public static class Delta {
        private String content;
        private String reasoning_content;
        private String role;
    }
}
