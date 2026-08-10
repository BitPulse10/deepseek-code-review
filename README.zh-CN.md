# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

![License](https://img.shields.io/github/license/BitPulse10/deepseek-code-review) ![GitHub stars](https://img.shields.io/github/stars/BitPulse10/deepseek-code-review)

> **让 AI 帮你审代码 —— 免费、开源、基于 DeepSeek。**

每一次 PR / push 都会自动得到一份结构化、可读的代码评审：直接发到 PR 上、显示在 Job Summary 里、或存成 Artifact。只需要一段 YAML。

## 为什么选 DeepSeek Code Review？

|  |  |
| --- | --- |
| **极致性价比** | 基于 DeepSeek —— 业界最便宜的 LLM API 之一，一次评审通常只要**几分钱**。详见[官方定价](https://platform.deepseek.com/)。 |
| **免费开源** | MIT 协议。无订阅、无按人头收费、无厂商锁定。 |
| **一分钟接入** | 复制一段 YAML，填上 API Key，完事。 |
| **记得上一轮** | 每次评审都会带上上一次的结论 —— 自动报告哪些问题**已修复**、哪些**仍存在**。 |
| **三种输出渠道** | PR 评论 · Job Summary · Artifact（或者就一个文件）。 |
| **中英双语** | 中文、英文、或中英完整版各一份。 |
| **流式输出** | 评审内容在 Actions 实时日志里逐字输出，等 build 的时候不无聊。 |

## 效果预览

| PR 评论（中文版） | PR 评论（英文版） |
| --- | --- |
| ![PR 评论（中文版）](docs/screenshots/pr-comment.png) | ![PR 评论（英文版）](docs/screenshots/pr-comment-en.png) |

| Job Summary（中文版） | Job Summary（英文版） |
| --- | --- |
| ![Job Summary（中文版）](docs/screenshots/job-summary.png) | ![Job Summary（英文版）](docs/screenshots/job-summary-en.png) |

| Artifact |
| --- |
| ![Artifact](docs/screenshots/artifact.png) |

## 快速开始

```yaml
steps:
  - uses: actions/checkout@v6
    with:
      fetch-depth: 0        # 必须：保证 base 和 head 提交都在本地

  - uses: BitPulse10/deepseek-code-review@v1
    with:
      base: ${{ github.event.pull_request.base.sha }}
      head: ${{ github.event.pull_request.head.sha }}
      api-key: ${{ secrets.DEEPSEEK_API_KEY }}
      # skip-lines: 5       # 可选：变更行数少于 5 时跳过评审
      # language: both      # 可选：zh（默认）/ en / both
      # stream: false       # 可选：关闭流式，等完整结果一次性返回
```

运行结束后，评审结果在 `review-result.md`，随便你怎么用：

```yaml
  - name: 写入 Job Summary
    run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

  - name: 上传为 Artifact
    uses: actions/upload-artifact@v7
    with:
      name: review-result
      path: review-result.md
```

**运行前准备**

- 一个 [DeepSeek API Key](https://platform.deepseek.com/) — 注册后，在 **API Keys** 页面创建一个
- 把它存成 GitHub Actions 的 secret，名字叫 `DEEPSEEK_API_KEY`：
  1. 打开仓库 → **Settings** → **Secrets and variables** → **Actions**
  2. 点 **New repository secret**
  3. **Name** 填 `DEEPSEEK_API_KEY`，**Value** 粘贴你的 Key → **Add secret**
  4. 在 workflow 里用 `${{ secrets.DEEPSEEK_API_KEY }}` 引用，**不要把 Key 直接写进 YAML**
- `actions/checkout` 配置 `fetch-depth: 0` — 必须：评审要执行 `git diff <base> <head>`，两个提交都得在本地（GitHub 默认浅克隆只保留最近 1 个提交）
  - **PR 场景**：`base` = `${{ github.event.pull_request.base.sha }}`，`head` = `${{ github.event.pull_request.head.sha }}`
  - **Push 场景**：`base` = `${{ github.event.before }}`，`head` = `${{ github.event.after }}`
## 工作流示例

### PR —— 评审 + 发/更新 PR 评论（完整闭环）

```yaml
name: DeepSeek Code Review on PR

on:
  pull_request:
    branches: [master]

permissions:
  contents: read
  pull-requests: write

jobs:
  review:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0

      # 把上一轮评审（如果有）写进 previous-review.md，
      # 供 action 做问题跟踪。
      - name: 获取上一轮评审
        uses: actions/github-script@v8
        with:
          script: |
            const fs = require('fs');
            const marker = '<!-- deepseek-code-review -->';
            let comments = [];
            let page = 1;
            while (true) {
              const { data } = await github.rest.issues.listComments({
                owner: context.repo.owner,
                repo: context.repo.repo,
                issue_number: context.issue.number,
                per_page: 100,
                page,
              });
              comments = comments.concat(
                data.filter(c =>
                  c.user.login === 'github-actions[bot]' && c.body && c.body.includes(marker)
                )
              );
              if (data.length < 100) break;
              page++;
            }
            const last = comments[comments.length - 1];
            fs.writeFileSync('previous-review.md', last ? last.body.replace(marker, '').trim() : '');

      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.pull_request.base.sha }}
          head: ${{ github.event.pull_request.head.sha }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}

      - name: 写入 Job Summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

      # 更新机器人上一条评论，或新建一条。
      # （分页逻辑同上，然后对 review-result.md + marker 做 updateComment / createComment）
      - name: 在 PR 上发/更新评审评论
        uses: actions/github-script@v8
        with:
          script: |
            const fs = require('fs');
            const marker = '<!-- deepseek-code-review -->';
            const body = fs.readFileSync('review-result.md', 'utf8') + '\n\n' + marker;
            let botComments = [];
            let page = 1;
            while (true) {
              const { data } = await github.rest.issues.listComments({
                owner: context.repo.owner,
                repo: context.repo.repo,
                issue_number: context.issue.number,
                per_page: 100,
                page
              });
              botComments = botComments.concat(data.filter(c =>
                c.user.login === 'github-actions[bot]' && c.body && c.body.includes(marker)
              ));
              if (data.length < 100) break;
              page++;
            }
            const last = botComments[botComments.length - 1];
            if (last) {
              await github.rest.issues.updateComment({
                owner: context.repo.owner,
                repo: context.repo.repo,
                comment_id: last.id,
                body
              });
            } else {
              await github.rest.issues.createComment({
                owner: context.repo.owner,
                repo: context.repo.repo,
                issue_number: context.issue.number,
                body
              });
            }
```

> 可直接使用的完整脚本见 [`main-pr.yml`](.github/workflows/main-pr.yml)。

### Push —— 评审整个 push，兼容分支新建/删除

```yaml
name: DeepSeek Code Review on Push

on:
  push:
    branches-ignore: [master]

jobs:
  review:
    # 跳过分支新建（before 全零）和分支删除（after 全零）
    if: github.event.before != '0000000000000000000000000000000000000000' && github.event.after != '0000000000000000000000000000000000000000'
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0

      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.before }}
          head: ${{ github.event.after }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}

      - name: 写入 Job Summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"
```

> 完整示例见 [`main-push.yml`](.github/workflows/main-push.yml)。

## 输入参数

| 参数 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `base` | ✅ | - | diff 的基线 ref/SHA（`git diff <base> <head>`）|
| `head` | ✅ | - | diff 的头 ref/SHA |
| `api-key` | ✅ | - | DeepSeek API Key |
| `skip-lines` | | `0` | 变更行数低于此值时跳过评审（`0` = 永不跳过）|
| `language` | | `zh` | 输出语言：`zh` / `en` / `both` |
| `result-file` | | `review-result.md` | 评审结果输出文件 |
| `previous-review-file` | | `previous-review.md` | 上一轮评审文件（可选，用于问题跟踪）|
| `stream` | | `true` | 流式输出到 job 日志（`true`）/ 等待完整结果后一次性返回（`false`）|

## 工作原理

```mermaid
flowchart LR
  A[Checkout with fetch-depth: 0] --> B["git diff <base> <head> -U20"]
  B --> C{"变更行数 < skip-lines?"}
  C -- 是 --> D[写入跳过提示]
  C -- 否 --> E[读取上一轮评审]
  E --> F[调用 DeepSeek]
  F --> G[写入 review-result.md]
  G --> H[你的 workflow：PR 评论 / summary / artifact]
```

1. 执行 `git diff <base> <head> -U20` 获取变更内容；
2. 统计变更行数，若低于 `skip-lines` 则写入"跳过"文件并结束；
3. 可选：读取上一轮评审（`previous-review-file`）用于问题跟踪；
4. 以结构化评审提示词调用 DeepSeek API；
5. 把评审结果写入 `result-file`（默认 `review-result.md`）。

## 输出渠道

Action 只负责写文件，怎么投递由你的 workflow 决定：

- **PR 评论** — 在 PR 上发/更新评论（见上文示例；带 marker 标识，只更新自己发的评论）
- **Job Summary** — `cat review-result.md >> "$GITHUB_STEP_SUMMARY"`，显示在 Actions 运行页
- **Artifact** — `actions/upload-artifact` 打包，网页可下载
- **原始文件** — 其他步骤直接读 `review-result.md`

## 上一轮评审跟踪

如果存在上一轮评审，Action 会把它拼进提示词，并明确要求模型：

- 指出本轮 diff 中哪些旧问题**已解决**；
- 仍存在的问题**继续报告**。

这样每次评审都是"跟进"而不是"从头再来"。用 `previous-review-file` 指定上一轮评审文件路径（默认 `previous-review.md`）。

## 本地开发

```bash
# 构建 fat jar
mvn -q -DskipTests clean package

# 本地构建 Action 镜像
docker build -t deepseek-review:local .

# 评审 HEAD~1 到 HEAD 的变更
docker run --rm -v "$(pwd):/github/workspace" \
  -e DEEPSEEK_API_KEY=你的key deepseek-review:local HEAD~1 HEAD
```

## 致谢

本项目灵感源于 [fuzhengwei](https://github.com/fuzhengwei)（小傅哥）的 `openai-code-review` 教学项目，由本人进行原创重构，在此大力推荐小傅哥的知识星球。

## 许可证

[MIT](LICENSE)
