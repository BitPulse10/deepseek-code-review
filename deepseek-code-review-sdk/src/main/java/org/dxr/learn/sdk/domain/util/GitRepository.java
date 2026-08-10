package org.dxr.learn.sdk.domain.util;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;

/**
 * Git 命令封装：获取 diff、统计变更行数。
 */
public class GitRepository {

    /**
     * 执行 git diff &lt;refs&gt; -U20，返回 diff 内容。
     * 退出码非 0 说明 git 执行失败，直接抛异常。
     */
    public String getDiff(String... refs) throws IOException, InterruptedException {
        List<String> args = new ArrayList<>(List.of("diff"));
        args.addAll(List.of(refs));
        args.add("-U20");
        return runGit(args);
    }

    /**
     * 统计 refs 范围内变更的总行数（新增 + 删除），用于跳过阈值判断。
     */
    public long countChangedLines(String... refs) throws IOException, InterruptedException {
        List<String> args = new ArrayList<>(List.of("diff", "--numstat"));
        args.addAll(List.of(refs));
        String out = runGit(args);

        return out.lines()
                .filter(line -> !StringUtils.isBlank(line))
                .mapToLong(line -> {
                    String[] p = line.split("\\t");
                    if (p.length < 2) {
                        return 0L;   // 非 numstat 格式行，直接跳过
                    }
                    return parseCount(p[0]) + parseCount(p[1]);
                })
                .sum();
    }

    private String runGit(List<String> args) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        cmd.add("git");
        cmd.add("-c");
        cmd.add("safe.directory=" + new File(".").getCanonicalPath());
        cmd.addAll(args);

        ProcessBuilder processBuilder = new ProcessBuilder(cmd);
        processBuilder.directory(new File("."));
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        CompletableFuture<String> outputFuture= CompletableFuture.supplyAsync(()->{
          try(var inputReader = process.inputReader(StandardCharsets.UTF_8))     {
              return String.join("\n", inputReader.lines().toList());
          }catch (IOException e) {
              throw new UncheckedIOException(e);
          }
        });
      if (!process.waitFor(60, TimeUnit.SECONDS)) {
          process.destroyForcibly();
          process.waitFor(5, TimeUnit.SECONDS);   // 等进程真正退出，避免资源残留
          outputFuture.cancel(true);              // 取消输出读取 Future（后台线程随流关闭自然结束）
          throw new IOException("git 执行超时（60 秒）：" + String.join(" ", cmd));
      }
        String output;
        try {
            output = outputFuture.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("等待 git 输出被中断", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof UncheckedIOException uio) {
                throw uio.getCause();   // 还原 lambda 里包装的原始 IOException，原样抛出
            }
            if (cause instanceof IOException io) {
                throw io;
            }
            throw new IOException("读取 git 输出失败", cause);
        }
        int exitCode = process.exitValue();
        if (exitCode != 0) {
            throw new IOException("git 执行失败（退出码 " + exitCode + "）：\n" + output);
        }
        return output;
    }

    private long parseCount(String s) {
        if ("-".equals(s)) {
            return 0;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}