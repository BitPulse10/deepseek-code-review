package org.dxr.learn.sdk.domain.util;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.commons.lang3.StringUtils;

/**
 * 评审结果文件读写：本轮结果落盘、读取上一轮结果。
 * <p>
 * 文件路径可通过环境变量覆盖，默认都在仓库根目录：
 * <ul>
 *     <li>REVIEW_RESULT_FILE   → review-result.md（本轮结果）</li>
 *     <li>PREVIOUS_REVIEW_FILE → previous-review.md（上一轮结果）</li>
 * </ul>
 */
public class ReviewResultFile {

    /** 写入本轮评审结果。 */
    public void write(String content) throws IOException {
        String path = resolvePath("REVIEW_RESULT_FILE", "review-result.md");
        Files.writeString(Path.of(path), content, StandardCharsets.UTF_8);
    }

    /** 读取上一轮评审结果；文件不存在或内容为空时返回 null。 */
    public String readPrevious() throws IOException {
        String path = resolvePath("PREVIOUS_REVIEW_FILE", "previous-review.md");
        File file = new File(path);
        if (!file.exists()) {
            return null;
        }
        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        return StringUtils.isBlank(content) ? null : content;
    }

    private String resolvePath(String envName, String defaultValue) {
        String path = System.getenv(envName);
        return StringUtils.isBlank(path) ? defaultValue : path;
    }
}