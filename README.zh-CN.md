# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

![License](https://img.shields.io/github/license/BitPulse10/deepseek-code-review) ![GitHub stars](https://img.shields.io/github/stars/BitPulse10/deepseek-code-review)

> **AI 自动代码评审 —— 免费、开源、基于 DeepSeek。**

每个 PR / push 都会自动得到一份结构化、可读的代码评审：发到 PR 上、显示在 Job Summary 里、或存成 Artifact 下载。只需一个 YAML 文件。

## 这个 Action 是做什么的

一句话：**给它一个 diff 范围和一个 DeepSeek Key，它就把代码评审写成一个 Markdown 文件（`review-result.md`）。**

你需要提供 3 个必填参数：

- `base` / `head`：要评审的提交范围（action 内部执行 `git diff <base> <head> -U20`）
- `api-key`：DeepSeek API Key

它内部做 4 件事：

1. 执行 `git diff <base> <head> -U20` 拿到变更内容；
2. 变更行数低于 `skip-lines`（默认 `0`）时，写入"跳过"说明并结束；
3. 如果存在 `previous-review-file`（默认 `previous-review.md`），把它带上做"上一轮问题跟踪"；
4. 调用 DeepSeek，把评审结果写入 `result-file`（默认 `review-result.md`）。

**它不做什么：** 不发 PR 评论、不上传 Artifact、不改你的代码。Action 只负责产出 `review-result.md` 这一个文件，怎么投递由你的 workflow 决定（见下文示例）。

| | |
| --- | --- |
| **便宜** | 基于 DeepSeek，一次评审通常只要**几分钱**。见[官方定价](https://platform.deepseek.com/)。 |
| **免费开源** | MIT 协议，无订阅、无按人头收费、无厂商锁定。 |
| **1 分钟接入** | 复制下面整个 YAML，填上 API Key 就完事。 |
| **记得上一轮** | 自动带上上一轮评审，报告哪些问题**已修复**、哪些**仍存在**。 |
| **三种输出渠道** | PR 评论 · Job Summary · Artifact（或就是一个文件）。 |
| **中英双语** | 中文、英文，或中英各一份完整报告。 |
| **流式输出** | 边生成边打印到 Actions 日志，不用对着空白页面干等。 |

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

## 快速开始（完整可复制）

把下面整个文件保存到你的仓库 `.github/workflows/deepseek-review.yml`，再按"运行前准备"配好 Secret 即可。

```yaml
name: DeepSeek Code Review

on:
  pull_request:

permissions:
  contents: read

jobs:
  review:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0        # 必须：base / head 两个提交都要在本地

      # ↓↓↓ 核心：你的评审 action 就这一句 ↓↓↓
      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.pull_request.base.sha }}
          head: ${{ github.event.pull_request.head.sha }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}
          # 可选参数（去掉注释即生效）：
          # skip-lines: 5        # 变更少于 5 行时跳过评审
          # language: both       # 输出语言：zh（默认）/ en / both
          # stream: true         # 默认 false（等完整结果）；true = 流式输出到日志
```

**运行前准备**

1. 注册 [DeepSeek](https://platform.deepseek.com/) 并创建一个 **API Key**；
2. 在仓库 **Settings → Secrets and variables → Actions** 新建 secret：Name 填 `DEEPSEEK_API_KEY`，Value 粘贴你的 Key；
    > 注意：这一页有两种 secret —— 请选 **Repository secrets**（仓库级），不要选 **Environment secrets**（环境级）。本项目的 workflow 没有声明 `environment:`，`${{ secrets.DEEPSEEK_API_KEY }}` 只会读取仓库级 secret；环境级 secret 只有在 job 里显式写了 `environment:` 时才会生效。
3. 保持 `fetch-depth: 0` 不变 —— action 要跑 `git diff <base> <head>`，两个提交都得在本地（GitHub 默认浅克隆只保留最新一个提交）。

**Push 场景**：把 `base` 换成 `${{ github.event.before }}`，`head` 换成 `${{ github.event.after }}`（完整示例见下文）。

**运行之后**：runner 工作目录里会出现 `review-result.md`，随你怎么用：

```yaml
      # 显示在 Actions 运行页
      - name: 写入 Job Summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

      # 或打包成 Artifact 下载
      - name: 上传 Artifact
        uses: actions/upload-artifact@v7
        with:
          name: review-result
          path: review-result.md
```

## 工作流示例

### PR —— 评审 + 自动发/更新 PR 评论（闭环，带上一轮跟踪）

机器人直接在 PR 上发评论，并**更新自己上一条评论**而不是重复刷屏；`previous-review.md` 让 action 能跟踪上一轮问题。

```yaml
name: DeepSeek Code Review on PR

on:
  pull_request:
    branches: [master]

permissions:
  contents: read
  pull-requests: write        # 发评论需要这个权限

jobs:
  review:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0

      # 把机器人上一条评审评论（如果有）写进 previous-review.md，
      # 供 action 做"上一轮问题跟踪"。
      - name: 获取上一轮评审
        uses: actions/github-script@v8
        with:
          script: |
            const fs = require('fs');
            const marker = '<!-- deepseek-code-review -->';
            const { data } = await github.rest.issues.listComments({
              owner: context.repo.owner, repo: context.repo.repo,
              issue_number: context.issue.number, per_page: 100
            });
            const last = data
              .filter(c => c.user.login === 'github-actions[bot]' && c.body?.includes(marker))
              .at(-1);
            fs.writeFileSync('previous-review.md', last ? last.body.replace(marker, '').trim() : '');

      # ↓↓↓ 核心：你的 action ↓↓↓
      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.pull_request.base.sha }}
          head: ${{ github.event.pull_request.head.sha }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}

      # 读 review-result.md，更新旧评论或新建评论
      - name: 发/更新评审评论
        uses: actions/github-script@v8
        with:
          script: |
            const fs = require('fs');
            const marker = '<!-- deepseek-code-review -->';
            const body = fs.readFileSync('review-result.md', 'utf8') + '\n\n' + marker;
            const { data } = await github.rest.issues.listComments({
              owner: context.repo.owner, repo: context.repo.repo,
              issue_number: context.issue.number, per_page: 100
            });
            const last = data
              .filter(c => c.user.login === 'github-actions[bot]' && c.body?.includes(marker))
              .at(-1);
            if (last) {
              await github.rest.issues.updateComment({
                owner: context.repo.owner, repo: context.repo.repo,
                comment_id: last.id, body
              });
            } else {
              await github.rest.issues.createComment({
                owner: context.repo.owner, repo: context.repo.repo,
                issue_number: context.issue.number, body
              });
            }
```

> 不需要"上一轮跟踪"的话，删掉"获取上一轮评审"那一步即可，action 照常工作。

### Push —— 评审整个 push（兼容分支新建/删除）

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

## 输入参数

| 参数 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `base` | ✅ | - | diff 的基线 ref/SHA（`git diff <base> <head>`） |
| `head` | ✅ | - | diff 的目标 ref/SHA |
| `api-key` | ✅ | - | DeepSeek API Key |
| `skip-lines` | | `0` | 变更行数低于此值时跳过评审（`0` = 永不跳过） |
| `language` | | `zh` | 输出语言：`zh` / `en` / `both` |
| `result-file` | | `review-result.md` | 评审结果写入的文件 |
| `previous-review-file` | | `previous-review.md` | 上一轮评审文件（可选，用于问题跟踪） |
| `stream` | | `false` | `false`：等完整结果一次性返回；`true`：流式输出到 job 日志 |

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
2. 统计变更行数，若低于 `skip-lines` 则写入"跳过"说明并结束；
3. 可选：读取 `previous-review-file`（默认 `previous-review.md`）用于问题跟踪；
4. 用结构化评审提示词调用 DeepSeek API；
5. 把评审结果写入 `result-file`（默认 `review-result.md`）。

## 上一轮评审跟踪

如果存在上一轮评审，action 会把它拼进提示词，并明确要求模型：

- 指出本轮 diff 中哪些旧问题**已解决**；
- 仍存在的问题**继续报告**。

这样每次评审都是"跟进"而不是"从头再来"。上一轮评审的内容由你的 workflow 负责准备（例如从 PR 上一条评论里取，见上面的闭环示例）。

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
