# DeepSeek Code Review

[English](README.md) | [中文](README.zh-CN.md)

AI code review for **git diffs**, powered by DeepSeek. This action generates a review for any `base...head` diff and writes the result to a file, ready to be fed into **PR comments**, **job summaries**, or **artifacts**.

## Features

- 🧠 DeepSeek-powered review with customizable prompt rules
- 🔁 **Previous-review tracking**: compare the current diff against the last review and report which issues are resolved / still open
- 🎚️ Skip threshold: skip review when changed lines are below a limit
- 📄 Result written to a file (`review-result.md`), leaving output channels (PR comment / summary / artifact) up to your workflow

## Usage

```yaml
steps:
  - uses: actions/checkout@v6
    with:
      fetch-depth: 0        # required so both base and head commits are available

  - uses: BitPulse10/deepseek-code-review@v1
    with:
      base: ${{ github.event.pull_request.base.sha }}
      head: ${{ github.event.pull_request.head.sha }}
      api-key: ${{ secrets.DEEPSEEK_API_KEY }}
      # skip-lines: 5      # optional: skip review when changed lines < 5
      # language: en       # optional: zh (default) / en / both
```

After the action runs, read the result and decide what to do with it:

```yaml
  - name: Add review to job summary
    run: cat review-result.md >> "$GITHUB_STEP_SUMMARY"

  - name: Upload review as artifact
    uses: actions/upload-artifact@v6
    with:
      name: review-result
      path: review-result.md
```

### PR comment (full closed loop)

```yaml
  - name: Comment review on PR
    if: github.event_name == 'pull_request'
    uses: actions/github-script@v7
    with:
      script: |
        const fs = require('fs');
        const marker = '<!-- deepseek-code-review -->';
        const body = fs.readFileSync('review-result.md', 'utf8') + '\n\n' + marker;
        // find the bot's previous comment (paged) and update it, or create a new one
        // full script: see .github/workflows/main-pr.yml in this repo
```

## Inputs

| Name | Required | Default | Description |
|---|---|---|---|
| `base` | ✅ | - | Base ref/SHA of the diff (three-dot range `base...head`) |
| `head` | ✅ | - | Head ref/SHA of the diff |
| `api-key` | ✅ | - | DeepSeek API key |
| `skip-lines` | | `0` | Skip review when changed lines are below this threshold |
| `language` | | `zh` | Output language: `zh` (default), `en`, `both` |
| `result-file` | | `review-result.md` | File to write the review result into |
| `previous-review-file` | | `previous-review.md` | Optional previous review for issue-resolution tracking |

## Outputs

The review is written to `result-file` (default `review-result.md`) in the workspace root. There is no separate output variable — read the file directly in later steps.

## Local development

```bash
mvn -q -DskipTests package
docker build -t deepseek-review:local .
docker run --rm -v $(pwd):/github/workspace \
  -e DEEPSEEK_API_KEY=your-key deepseek-review:local HEAD~1 HEAD
```

## Acknowledgements

This project is inspired by [fuzhengwei](https://github.com/fuzhengwei) (小傅哥)'s `openai-code-review` tutorial project and has been originally refactored by me. I highly recommend fuzhengwei's Knowledge Planet.

## License

[MIT](LICENSE)
