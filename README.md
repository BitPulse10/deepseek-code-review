# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

![License](https://img.shields.io/github/license/BitPulse10/deepseek-code-review) ![GitHub stars](https://img.shields.io/github/stars/BitPulse10/deepseek-code-review)

> **AI code review on autopilot — free, open source, and powered by DeepSeek.**

Every PR and push gets a structured, human-readable review automatically: posted straight to the PR, shown in the job summary, or saved as an artifact. One YAML snippet is all it takes.

## Why DeepSeek Code Review?

|  |  |
| --- | --- |
| **Cost-friendly** | Powered by DeepSeek, one of the most affordable LLM APIs on the market — a review typically costs **a few cents**. See [official pricing](https://platform.deepseek.com/). |
| **Free & open source** | MIT licensed. No subscription, no per-seat fees, no vendor lock-in. |
| **1-minute setup** | Copy a YAML snippet, add your API key, done. |
| **Remembers last time** | Includes the previous review in every new one — reports which issues are **fixed** and which are **still open**. |
| **Three output channels** | PR comment · job summary · artifact (or just a file). |
| **Bilingual** | Chinese, English, or a complete report in both. |
| **Streaming output** | The review types out live in the Actions log while you wait — no more staring at a blank build. |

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

## Quick Start

```yaml
steps:
  - uses: actions/checkout@v6
    with:
      fetch-depth: 0        # required: base & head commits must exist locally

  - uses: BitPulse10/deepseek-code-review@v1
    with:
      base: ${{ github.event.pull_request.base.sha }}
      head: ${{ github.event.pull_request.head.sha }}
      api-key: ${{ secrets.DEEPSEEK_API_KEY }}
      # skip-lines: 5       # optional: skip review when changed lines < 5
      # language: both      # optional: zh (default) / en / both
      # stream: false       # optional: wait for the full result instead of streaming
```

When the action finishes, the review is in `review-result.md`. Use it however you like:

```yaml
  - name: Add review to job summary
    run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

  - name: Upload review as artifact
    uses: actions/upload-artifact@v7
    with:
      name: review-result
      path: review-result.md
```

**Before you run**

- A [DeepSeek API key](https://platform.deepseek.com/) — sign up, then create a key under **API Keys**
- Add it as a GitHub Actions secret named `DEEPSEEK_API_KEY`:
  1. Go to your repository → **Settings** → **Secrets and variables** → **Actions**
  2. Click **New repository secret**
  3. **Name**: `DEEPSEEK_API_KEY`, **Value**: paste your key → **Add secret**
  4. Reference it in workflows as `${{ secrets.DEEPSEEK_API_KEY }}` — never hardcode the key in YAML
- `actions/checkout` with `fetch-depth: 0` — required: the review runs `git diff <base> <head>`, so both commits must exist locally (the default shallow clone keeps only the latest commit)
  - **PR**: `base` = `${{ github.event.pull_request.base.sha }}`, `head` = `${{ github.event.pull_request.head.sha }}`
  - **Push**: `base` = `${{ github.event.before }}`, `head` = `${{ github.event.after }}`
## Workflow Examples

### PR — review + post/update a PR comment (closed loop)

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

      # Write the previous review (if any) into previous-review.md
      # so the action can track resolved / unresolved issues.
      - name: Fetch previous review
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

      - name: Add review to job summary
        run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

      # Update the bot's last comment, or create a new one.
      # (Same paging logic as "Fetch previous review", then
      #  updateComment / createComment with review-result.md + marker.)
      - name: Comment review on PR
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

> The complete, production-ready scripts live in [`main-pr.yml`](.github/workflows/main-pr.yml).

### Push — review the whole push, skip branch create/delete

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

> Full example: [`main-push.yml`](.github/workflows/main-push.yml).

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
| `stream` | | `true` | Stream the review to the job log (`true`) or wait for the full result (`false`) |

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

1. Runs `git diff <base> <head> -U20` to get the change set.
2. Counts changed lines; if below `skip-lines`, writes a "skipped" file and stops.
3. Optionally loads the previous review (from `previous-review-file`) for issue tracking.
4. Calls the DeepSeek API with a structured review prompt.
5. Writes the review to `result-file` (default `review-result.md`).

## Output Channels

The action only writes a file — how it is delivered is up to your workflow:

- **PR comment** — post/update a comment on the PR (see example above; marker-based, so it only touches its own comment)
- **Job summary** — `cat review-result.md >> "$GITHUB_STEP_SUMMARY"` shows it on the Actions run page
- **Artifact** — `actions/upload-artifact` makes it downloadable
- **Raw file** — any other step can read `review-result.md`

## Previous Review Tracking

If a previous review exists, the action includes it in the prompt and explicitly asks the model to:

- identify which previously-reported issues are **resolved** by this diff,
- keep reporting issues that are **still open**.

This turns every review into a follow-up instead of a from-scratch pass. Set `previous-review-file` to the path of the last review (default `previous-review.md`).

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
