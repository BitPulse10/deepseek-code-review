# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

基于 **DeepSeek** 的 **git diff** AI 代码评审。本 Action 对任意 `base...head` 的变更生成评审意见，并把结果写入文件，方便接入 **PR 评论**、**Job Summary** 或 **Artifact**。

## 特性

- 🧠 DeepSeek 驱动，提示词规则可配置
- 🔁 **上一轮评审跟踪**：结合本轮 diff 与上一轮评审，指出哪些问题已解决、哪些仍存在
- 🎚️ 跳过阈值：变更行数低于阈值时不评审
- 📄 结果写入文件（`review-result.md`），输出渠道（PR 评论 / summary / artifact）由你的 workflow 决定

## 用法

```yaml
steps:
  - uses: actions/checkout@v6
    with:
      fetch-depth: 0        # 必须：保证 base 和 head 两个提交都能取到

  - uses: BitPulse10/deepseek-code-review@v1
    with:
      base: ${{ github.event.pull_request.base.sha }}
      head: ${{ github.event.pull_request.head.sha }}
      api-key: ${{ secrets.DEEPSEEK_API_KEY }}
      # skip-lines: 5      # 可选：变更行数少于 5 时跳过评审
      # language: en       # 可选：zh（默认）/ en / both
```

运行后读取结果文件，自行决定怎么用：

```yaml
  - name: 写入 Job Summary
    run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

  - name: 上传为 Artifact
    uses: actions/upload-artifact@v6
    with:
      name: review-result
      path: review-result.md
```

### 发 PR 评论（完整闭环）

```yaml
  - name: 在 PR 上发/更新评审评论
    if: github.event_name == 'pull_request'
    uses: actions/github-script@v7
    with:
      script: |
        const fs = require('fs');
        const marker = '<!-- deepseek-code-review -->';
        const body = fs.readFileSync('review-result.md', 'utf8') + '\n\n' + marker;
        // 分页找到机器人上一条评论并更新；没有则新建
        // 完整脚本见本仓库 .github/workflows/main-pr.yml
```

## 输入参数

| 参数 | 必填 | 默认值 | 说明 |
|---|---|---|---|
| `base` | ✅ | - | diff 的基线 ref/SHA（三点区间 `base...head`）|
| `head` | ✅ | - | diff 的头 ref/SHA |
| `api-key` | ✅ | - | DeepSeek API Key |
| `skip-lines` | | `0` | 变更行数低于此值跳过评审 |
| `language` | | `zh` | 输出语言：`zh`（默认）/ `en` / `both` |
| `result-file` | | `review-result.md` | 评审结果输出文件 |
| `previous-review-file` | | `previous-review.md` | 上一轮评审文件（可选，用于问题跟踪）|

## 输出

评审结果写入工作目录根下的 `result-file`（默认 `review-result.md`）。Action 不提供独立输出变量——后续步骤直接读文件即可。

## 本地开发

```bash
mvn -q -DskipTests package
docker build -t deepseek-review:local .
docker run --rm -v $(pwd):/github/workspace \
  -e DEEPSEEK_API_KEY=你的key deepseek-review:local HEAD~1 HEAD
```

## 致谢

本项目灵感源于 [fuzhengwei](https://github.com/fuzhengwei)（小傅哥）的 `openai-code-review` 教学项目，由本人进行原创重构，在此大力推荐小傅哥的知识星球。

## 许可证

[MIT](LICENSE)
