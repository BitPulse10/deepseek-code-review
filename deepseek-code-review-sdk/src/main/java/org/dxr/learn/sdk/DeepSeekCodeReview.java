package org.dxr.learn.sdk;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class DeepSeekCodeReview {

    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("DeepSeekCodeReview开始执行！");
        String diffCode = getGitDiff();
        System.out.println("评审代码：\n" + diffCode);
    }

    /**
     * 执行 git diff HEAD~1 HEAD，返回 diff 内容。
     * 退出码非 0 说明 git 执行失败，直接抛异常，不让程序带着错误往下跑。
     */
    private static String getGitDiff() throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder("git", "diff", "HEAD~1", "HEAD");
        processBuilder.directory(new File("."));
        processBuilder.redirectErrorStream(true); // 1. stderr 并进 stdout，错误信息不丢

        Process process = processBuilder.start();

        // 2. try-with-resources：读完自动关，不用记 close()
        //    inputReader() 是 Java 17+ 的方法，连 InputStreamReader/BufferedReader 都省了
        try (var reader = process.inputReader(StandardCharsets.UTF_8)) {
            String diff = String.join("\n", reader.lines().toList()); // 3. 换行保留

            int exitCode = process.waitFor(); // 4. 等 git 干完，拿退出码
            if (exitCode != 0) { // 5. 非 0 = 出错，立刻停下
                throw new IOException("git diff 执行失败（退出码 " + exitCode + "）：\n" + diff);
            }
            return diff;
        }
    }
}