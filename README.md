# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

![License](https://img.shields.io/github/license/BitPulse10/deepseek-code-review) ![GitHub stars](https://img.shields.io/github/stars/BitPulse10/deepseek-code-review)

> **AI code review on autopilot — free, open source, and powered by DeepSeek.**

Every PR and push gets a structured, human-readable review automatically: posted to the PR, shown in the job summary, or saved as an artifact. One YAML file is all it takes.

## What this action does

In one sentence: **give it a diff range and a DeepSeek key, and it writes the review as a Markdown file (`review-result.md`).**

Three required inputs:

- `base` / `head` — the commit range to review (the action runs `git diff <base> <head> -U20`)
- `api-key` — your DeepSeek API key

Inside, it does 4 things:

1. Runs `git diff <base> <head> -U20` to get the change set;
2. If changed lines are below `skip-lines` (default `0`), writes a "skipped" message and stops;
3. If a `previous-review-file` exists (default `previous-review.md`), includes it to track previously-reported issues;
4. Calls DeepSeek and writes the review to `result-file` (default `review-result.md`).

**What it does NOT do:** it doesn't post PR comments, upload artifacts, or modify your code. The action only produces `review-result.md`; how you deliver it is up to your workflow (see examples below).

| | |
| --- | --- |
| **Cost-friendly** | Powered by DeepSeek — a review typically costs **a few cents**. See [official pricing](https://platform.deepseek.com/). |
| **Free & open source** | MIT licensed. No subscription, no per-seat fees, no vendor lock-in. |
| **1-minute setup** | Copy the full YAML below, add your API key, done. |
| **Remembers last time** | Includes the previous review in every new one — reports which issues are **fixed** and which are **still open**. |
| **Three output channels** | PR comment · job summary · artifact (or just a file). |
| **Bilingual** | Chinese, English, or a complete report in both. |
| **Streaming output** | The review types out live in the Actions log — no more staring at a blank build. |

## Screenshots

| PR comment (中文) | PR comment (EN) |
| --- | --- |
| ![PR comment (中文)](docs/screenshots/pr-comment.png) | ![PR comment (EN)](docs/screenshots/pr-comment-en.png) |

| Job summary (中文) | Job summary (EN) |
| --- | --- |
| ![Job summary (中文)](docs/screenshots/job-summary.png) | ![Job summary (EN)](docs/screenshots/job-summary-en.png) |

| Artifact |
| --- |
| ![Artifact](docs/screenshots/artifact.png) |

## Quick Start (copy & paste)

Save this entire file as `.github/workflows/deepseek-review.yml` in your repository, add the secret (see below), done.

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
          fetch-depth: 0        # required: base & head commits must exist locally

      # ↓↓↓ The action: this single step does the review ↓↓↓
      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.pull_request.base.sha }}
          head: ${{ github.event.pull_request.head.sha }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}
          # Optional inputs (uncomment to enable):
          # skip-lines: 5        # skip review when changed lines < 5
          # language: both       # output language: zh (default) / en / both
          # stream: true         # default false (wait for full result); true = stream to log
```

**Before you run**

1. Sign up at [DeepSeek](https://platform.deepseek.com/) and create an **API Key**;
2. In your repository, go to **Settings → Secrets and variables → Actions** and add a secret named `DEEPSEEK_API_KEY` with your key as the value;
    > Note: that page has two kinds of secrets — choose **Repository secrets**, not **Environment secrets**. These workflows do not declare an `environment:`, so `${{ secrets.DEEPSEEK_API_KEY }}` only resolves repository-level secrets; environment secrets only take effect when a job declares an `environment:`.
3. Keep `fetch-depth: 0` — the action runs `git diff <base> <head>`, so both commits must exist locally (the default shallow clone only keeps the latest commit).

**For push events**: use `base: ${{ github.event.before }}` and `head: ${{ github.event.after }}` (full example below).

**After it runs**: `review-result.md` is created in the runner's working directory. Use it however you like:

```yaml
      # Show it on the Actions run page
      - name: Add review to job summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

      # Or save it as a downloadable artifact
      - name: Upload review as artifact
        uses: actions/upload-artifact@v7
        with:
          name: review-result
          path: review-result.md
```

## Workflow Examples

### PR — review + post/update a PR comment (closed loop, with previous-review tracking)

The bot posts the review as a PR comment and **updates its own previous comment** instead of spamming new ones; `previous-review.md` lets the action track previously-reported issues.

```yaml
name: DeepSeek Code Review on PR

on:
  pull_request:
    branches: [master]

permissions:
  contents: read
  pull-requests: write        # required to post comments

jobs:
  review:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0

      # Write the bot's last review comment (if any) into previous-review.md
      # so the action can track resolved / unresolved issues.
      - name: Fetch previous review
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

      # ↓↓↓ The action: this single step does the review ↓↓↓
      - uses: BitPulse10/deepseek-code-review@v1
        with:
          base: ${{ github.event.pull_request.base.sha }}
          head: ${{ github.event.pull_request.head.sha }}
          api-key: ${{ secrets.DEEPSEEK_API_KEY }}

      # Read review-result.md, update the old comment or create a new one
      - name: Post / update review comment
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

> No previous-review tracking needed? Just delete the "Fetch previous review" step — the action still works.

### Push — review the whole push (skips branch create/delete)

```yaml
name: DeepSeek Code Review on Push

on:
  push:
    branches-ignore: [master]

jobs:
  review:
    # Skip branch creation (before = all-zero) and deletion (after = all-zero)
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

      - name: Add review to job summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"
```

## Inputs

| Name | Required | Default | Description |
| --- | --- | --- | --- |
| `base` | ✅ | - | Base ref/SHA of the diff (`git diff <base> <head>`) |
| `head` | ✅ | - | Head ref/SHA of the diff |
| `api-key` | ✅ | - | DeepSeek API key |
| `skip-lines` | | `0` | Skip review when changed lines are below this threshold (`0` = never skip) |
| `language` | | `zh` | Output language: `zh` / `en` / `both` |
| `result-file` | | `review-result.md` | File to write the review result into |
| `previous-review-file` | | `previous-review.md` | Optional previous review used for issue-resolution tracking |
| `stream` | | `false` | `false`: wait for the full result; `true`: stream to the job log |

## How It Works

```mermaid
flowchart LR
  A[Checkout with fetch-depth: 0] --> B["git diff <base> <head> -U20"]
  B --> C{"Changed lines < skip-lines?"}
  C -- yes --> D[Write skip message]
  C -- no --> E[Load previous review]
  E --> F[Call DeepSeek]
  F --> G[Write review-result.md]
  G --> H[Your workflow: PR comment / summary / artifact]
```

1. Runs `git diff <base> <head> -U20` to get the change set;
2. Counts changed lines; if below `skip-lines`, writes a "skipped" message and stops;
3. Optionally loads the previous review (`previous-review-file`) for issue tracking;
4. Calls the DeepSeek API with a structured review prompt;
5. Writes the review to `result-file` (default `review-result.md`).

## Previous Review Tracking

If a previous review exists, the action includes it in the prompt and explicitly asks the model to:

- identify which previously-reported issues are **resolved** by this diff;
- keep reporting issues that are **still open**.

This turns every review into a follow-up instead of a from-scratch pass. The previous review content is prepared by your workflow (for example, taken from the bot's last PR comment — see the closed-loop example above).

## Local Development

```bash
# build the fat jar
mvn -q -DskipTests clean package

# build the action image locally
docker build -t deepseek-review:local .

# run a review between HEAD~1 and HEAD
docker run --rm -v "$(pwd):/github/workspace" \
  -e DEEPSEEK_API_KEY=your-key deepseek-review:local HEAD~1 HEAD
```

## Acknowledgements

This project is inspired by [fuzhengwei](https://github.com/fuzhengwei) (小傅哥)'s `openai-code-review` tutorial project, and has been originally refactored by me. I highly recommend fuzhengwei's Knowledge Planet (知识星球).

## License

[MIT](LICENSE)
