package org.dxr.learn.sdk;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;
import org.dxr.learn.sdk.domain.model.ChatCompletionRequest;
import org.dxr.learn.sdk.domain.model.ChatCompletionSyncResponse;

import com.alibaba.fastjson2.JSON;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * DeepSeek 代码评审工具入口
 * <p>
 * 获取最近一次提交（HEAD~1..HEAD）的 diff 内容，作为代码评审的输入。
 */
public class DeepSeekCodeReview {
    private static final int DEFAULT_SKIP_LINES = 0;   // 0 = 默认永不跳过，需显式开启

    /**
     * 程序入口：获取最近一次提交的 diff 内容并打印，作为代码评审的输入。
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("DeepSeekCodeReview开始执行！");
        String[] refs = args.length > 0 ? args : new String[]{"HEAD~1", "HEAD"};
        String diffCode = getGitDiff(refs);
        int skipThreshold = parseSkipThreshold();
        long changedLines = countChangedLines(refs);
        if(changedLines < skipThreshold){
            System.out.println("本次提交变更行数小于跳过阈值，不进行代码评审。");
            return;
        }

//        System.out.println("评审代码：\n" + diffCode);
        String reviewResult = DeepSeekReview(diffCode);
        System.out.println("代码评审结果：\n" + reviewResult);
    }

    private static String DeepSeekReview(String diffCode) throws IOException {
       //1.鉴权 从环境变量读API key
        String apiKey=System.getenv("DEEPSEEK_API_KEY");
        if(StringUtils.isBlank(apiKey)){
            throw new IllegalStateException("缺少环境变量 DEEPSEEK_API_KEY");
        }
        // 2.用模型的类构造请求体，fastJson自动序列化
        String prompt = """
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
    """;
        ChatCompletionRequest requestBody = new ChatCompletionRequest();
        requestBody.setMessages(List.of(
                new ChatCompletionRequest.Prompt("system", prompt),
                new ChatCompletionRequest.Prompt("user", "请根据代码的 diff 内容给出代码进行评审。\n" + diffCode)
        ));
        // 3.组装HTTP请求
        Request request =new Request.Builder()
                .url("https://api.deepseek.com/chat/completions")
                .post(RequestBody.create(JSON.toJSONString(requestBody),MediaType.get("application/json")))
                .header("Authorization", "Bearer " + apiKey)
                .build();

        //4.发送、校验、解析
        OkHttpClient client =new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)    // 建连超时（默认10s，够）
                .writeTimeout(30, TimeUnit.SECONDS)      // 写请求体（默认10s）
                .readTimeout(120, TimeUnit.SECONDS)      // ★ 读响应——LLM 生成慢，给足
                .build();
        try(Response response = client.newCall(request).execute()){
            if(!response.isSuccessful()){
                throw new IOException("DeepSeek调用失败：HTTP" +response.code());
            }
            ChatCompletionSyncResponse result=JSON.parseObject(response.body().string(), ChatCompletionSyncResponse.class);
            return result.getChoices().getFirst().getMessage().getContent();
        }
    }

    /**
     * 执行 git diff HEAD~1 HEAD，返回 diff 内容。
     * 退出码非 0 说明 git 执行失败，直接抛异常，不让程序带着错误往下跑。
     */
    private static String getGitDiff(String...refs) throws IOException, InterruptedException {
        List<String> args=new ArrayList<>(List.of("diff"));
        args.addAll(List.of(refs));
        args.add("-U20");
        return runGit(args);

    }

    public static  long countChangedLines(String...refs) throws IOException, InterruptedException {
        List<String> args = new ArrayList<>(List.of("diff", "--numstat"));
        args.addAll(List.of(refs));
        String out =runGit(args);

        return out.lines().filter(
                line->!StringUtils.isBlank(line))
                        .mapToLong(line->{
                            String[]p=line.split("\\t");
                            if (p.length < 2) return 0L;   // 非 numstat 格式行，直接跳过
                            return parseCount(p[0])+parseCount(p[1]);
                        })
                .sum();

    }

    private static long parseCount(String s) {
        if("-".equals(s)) return 0;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parseSkipThreshold() {
        String v = System.getenv("REVIEW_SKIP_LINES");
        if (StringUtils.isBlank( v)) return DEFAULT_SKIP_LINES;      // 默认 0 = 永不跳过。
        try {
            return Math.max(0, Integer.parseInt(v));   // 负数也当 0
        } catch (NumberFormatException e) {
            return DEFAULT_SKIP_LINES;                                // 默认 0 = 永不跳过。
        }
    }
    private static String runGit(List<String> args) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        cmd.add("git");
        cmd.addAll(args);

        ProcessBuilder processBuilder = new ProcessBuilder(cmd);
        processBuilder.directory(new File("."));
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();
        try (var inputReader = process.inputReader(StandardCharsets.UTF_8)) {
            String output = String.join("\n", inputReader.lines().toList());
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IOException("git 执行失败（退出码 " + exitCode + "）：\n" + output);
            }
            return output;
        }
    }
}