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
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        try(var inputReader = process.inputReader(StandardCharsets.UTF_8)){
            String diffCode = String.join("\n", inputReader.lines().toList());
            int exitCode = process.waitFor();
            if (exitCode != 0){
                throw new IOException("git diff 执行失败（退出码 " + exitCode + "）：\n" + diffCode);
            }
            return diffCode;
        }

    }

}