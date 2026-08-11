package org.dxr.learn.sdk.domain.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;
import org.dxr.learn.sdk.domain.model.ChatCompletionRequestDTO;
import org.dxr.learn.sdk.domain.model.ChatCompletionStreamChunkDTO;
import org.dxr.learn.sdk.domain.model.ChatCompletionSyncResponseDTO;

import com.alibaba.fastjson2.JSON;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * DeepSeek API 客户端：拼提示词、发请求、解析响应。
 */
public class DeepSeekClient {

    private final OkHttpClient httpClient;

    public DeepSeekClient() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)    // 建连超时
                .writeTimeout(30, TimeUnit.SECONDS)      // 写请求体
                .readTimeout(120, TimeUnit.SECONDS)      // 读响应——LLM 生成慢，给足
                .build();
    }

    /**
     * 对 diff 进行评审。
     *
     * @param diff 本次变更的 diff 内容
     * @param previousReview 上一轮评审结果，没有则为 null
     * @return 评审结果
     */
    public String review(String diff, String previousReview) throws IOException {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (StringUtils.isBlank(apiKey)) {
            throw new IllegalStateException("缺少环境变量 DEEPSEEK_API_KEY");
        }
        boolean stream = System.getenv("REVIEW_STREAM") == null
                || Boolean.parseBoolean(System.getenv("REVIEW_STREAM"));   // 默认 false

        ChatCompletionRequestDTO requestBody = new ChatCompletionRequestDTO();
        requestBody.setStream(stream);
        requestBody.setMessages(List.of(
                new ChatCompletionRequestDTO.Prompt("system", buildSystemPrompt()),
                new ChatCompletionRequestDTO.Prompt("user", buildUserContent(diff, previousReview))
        ));

        Request request = new Request.Builder()
                .url("https://api.deepseek.com/chat/completions")
                .post(RequestBody.create(JSON.toJSONString(requestBody), MediaType.get("application/json")))
                .header("Authorization", "Bearer " + apiKey)
                .build();

        if (stream) {
            return reviewStreaming(request);
        } else {
            return reviewSync(request);
        }
    }

    private String reviewStreaming(Request request) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            if (!response.isSuccessful()) {
                throw new IOException(
                        ("DeepSeek调用失败：HTTP " + response.code() + "，响应体：" + responseBody.string()));
            }
            StringBuilder stringBuilder = new StringBuilder();
            //用byteStream +UTF-8解码
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader((responseBody.byteStream()), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data: ")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) {
                        break;               // SSE 结束标记
                    }
                    ChatCompletionStreamChunkDTO chunk = JSON.parseObject(data, ChatCompletionStreamChunkDTO.class);
                    if (chunk.getChoices() == null || chunk.getChoices().isEmpty()) {
                        continue;
                    }
                    ChatCompletionStreamChunkDTO.Delta delta = chunk.getChoices().getFirst().getDelta();
                    if (delta == null || delta.getContent() == null) {
                        continue;
                    }
                    stringBuilder.append(delta.getContent());
                    System.out.print(delta.getContent());
                    System.out.flush();
                }
            }
            System.out.println();
            return  stringBuilder.toString();
        }
    }

    private String reviewSync(Request request) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            String bodyText = body.string();
            if (!response.isSuccessful()) {
                throw new IOException("DeepSeek调用失败：HTTP " + response.code() + "，响应体：" + bodyText);
            }
            ChatCompletionSyncResponseDTO result = JSON.parseObject(bodyText, ChatCompletionSyncResponseDTO.class);
            String content = result.getChoices().getFirst().getMessage().getContent();
            System.out.println(content);
            return content;
        }
    }

    private String buildSystemPrompt() {
        return """
                你是一名资深代码评审专家。请根据下面的 git diff 对本次变更进行评审。
                
                评审规则（必须遵守）：
                1. 只评审 diff 中可见的变更，不要臆测 diff 之外的内容。
                2. 对于导入、依赖版本、注释、空行、格式化这类低风险变更：如果没有实际问题，
                   直接说"无实质问题"，不要为了显得专业而强行找毛病。
                3. 如果某个标识符的用法不在 diff 范围内，只能说"在本次变更中未见使用"，
                   不要断言"这是冗余/未使用"。
                4. 每条问题给出：文件、行号、严重程度（高/中/低）、问题说明、修改建议。
                5. 最后输出等级：优秀 / 及格 / 不太好 / 很差，并附一句话理由。
                6. 无罪推定：只有当输入中给出的信息能确定存在问题时才报告。
                   兼容性/环境类问题（Java 版本、依赖版本等）必须依据输入中提供的
                   项目配置（如 pom.xml）判断；输入中未提供的，不要臆测，直接跳过。
                7. 上一轮评审跟踪（仅当 pull_request 场景且上下文包含上一轮评审结果时生效）
                    7.1 逐条核对上一轮评审提出的问题，结合本轮 diff 判定状态：已解决、未解决或无法核验（相关代码已不在本轮变更范围）。
                    7.2 在结果中单列“上一轮问题跟踪”小节：每条列出原问题、当前状态与判定依据。
                    7.3 未解决的问题必须保留并纳入本轮评审，说明其仍未满足的具体证据；严重程度如无变化则保持原等级。
                    7.4 无法核验的问题标注“无法核验”，不得臆断；对本轮 diff 的评审仍遵循规则 4（格式）与规则 6（无罪推定）。
                """ + languageInstruction();
    }


    /**
     * 根据 REVIEW_LANGUAGE 生成输出语言指令：zh（默认）/ en / both。
     */

    private String languageInstruction() {

        String lang = System.getenv("REVIEW_LANGUAGE");

        if ("en".equalsIgnoreCase(lang)) {

            return "\n【输出语言】Please output the entire review result in English.";

        }

        if ("both".equalsIgnoreCase(lang)) {

            return "\n【输出语言】请以中英双语各输出一份完整的评审报告：先完整输出【中文版】评审报告，再完整输出【English "
                    + "Version】评审报告；两份各自独立完整、结构一致，不要逐条中英交替，也不要省略内容。";
        }

        return "\n【输出语言】请使用中文输出评审结果。";

    }


    private String buildUserContent(String diff, String previousReview) {
        String content = "请根据代码的 diff 内容给出代码进行评审。\n" + diff;
        if (StringUtils.isNotBlank(previousReview)) {
            content += "\n\n【以下是上一轮PR评审结果,根据规则做出评审。】\n" + previousReview;
        }
        return content;
    }
}