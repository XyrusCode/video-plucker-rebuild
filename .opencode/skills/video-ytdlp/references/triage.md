# Triage: failure signatures → cause → fix

Classify with the app's own predicates before touching anything. All three live in
`core/data/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/data/service/`: `FailureClassifier.kt`, `Formatters.kt`, `IssueHelper.kt`.

## Order of operations

1. Get the exact stderr text (Sentry event, the Report action's pre-filled issue, or
   `adb logcat -s DownloadService`).
2. Run it through the three predicates below. That determines whether this is network, staleness,
   or auth — three different fixes.
3. Check `yt-dlp/yt-dlp` issues/releases for that extractor **before** changing app code.
4. If it is staleness, let the self-update path handle it; do not hand-patch options.
5. If it is genuinely app logic, change one flag/fallback and add a unit test to
   `RetryPolicyTest` or a new classifier test.

## `isNetworkError(message)` — transport went away

Lowercased substring match, **after** excluding login-gate messages. Also true for
`http error 5\d\d`.

Signatures: `errno 101`, `errno 104`, `errno 105`, `errno 110`, `errno 111`, `errno 113`,
`errno 32`, `errno -2`, `errno -3`, `errno -4`, `errno -5`, `network is unreachable`,
`network is down`, `no route to host`, `name or service not known`,
`temporary failure in name resolution`, `no address associated with hostname`, `getaddrinfo`,
`connection timed out`, `connection reset by peer`, `connection refused`,
`connection aborted`, `broken pipe`, `timed out`, `unable to download`,
`incomplete data received`, `incompleteread`, `unexpected eof`.

Bias is deliberate: a false "network" costs a wasted self-update, a false "stale engine" costs a
pointless multi-MB download over a link that just died.

## `isStaleEngineError(message)` — binary too old for the site

Signatures: `precondition check failed`, `unable to extract`, `http error 400`,
`http error 403`, `http error 429`, `confirm you are on the latest version`,
`nsig extraction failed`, `sign in to confirm`, `please report this issue`,
`requested format is not available`, `no video formats found`, `format not found`,
`video not available`, `tiktok.*sign in`, `tiktok.*bot`, `tiktok.*impersonator`,
`impersonator`, `sign in to`, `login required`, `not a bot`, `captcha`,
`verify you are human`, `forbidden`, `rate limit`, `too many requests`.

Transport strings are intentionally absent here — they belong to `isNetworkError`.

## `isLoginGateMessage(message)` — needs cookies

Signatures: `only available to registered users`, `only available for registered users`,
`available to registered users`, `available for registered users`,
`sign in to confirm you're not a bot`, `sign in to verify`, `requires authentication`,
`requires login`, `must be logged in`, `login required`, `please sign in`, `please log in`,
`not a bot`, `account is required`, `http error 401`, `unauthorized`,
`no video could be found for this tweet`, `no video formats found`, `could not find video`.

User-facing text is `loginRequiredMessage(platform)`: "…Open Settings → Cookies → <platform>
and log in (or import a cookies.txt file), then try again."

## Retry state machine (`nextAction`)

```
!network && !stale                      -> FAIL
!autoResume && !stale                   -> FAIL
network && attempts >= 3                -> PAUSE   (keeps the partial)
!online                                 -> WAIT_FOR_NETWORK
stale                                   -> UPDATE_ENGINE_AND_RETRY  (free: no budget spent)
else                                    -> RETRY
```

- `MAX_AUTO_ATTEMPTS = 3`, counted **consecutively**: any forward progress resets it
  (`nextAttemptCount` returns 0 when percent rises).
- `WAIT_FOR_NETWORK` releases the wake lock and waits for a validated network, then a settle
  delay. Timeout → `PAUSED` with "paused after N retries".
- Stale-engine retry costs no budget, so it can happen even after the network budget is spent.
- Failure kinds recorded in History: `network`, `stale_engine`, `login_required`, `other`.

## Signature table

| Signature | Likely cause | Fix |
|---|---|---|
| `Sign in to confirm you're not a bot` (YouTube) | datacenter IP / no cookies | import cookies.txt for YouTube (WebView login cannot supply SAPISID) |
| `Video unavailable` / `Private video` | genuinely gone or private | not an app bug; surface the message |
| `Requested format is not available` | format string too strict, or stale extractor | confirm the `/b` fallback is present; else self-update |
| `Unable to extract … nsig` | YouTube player change | self-update first; if still broken, upstream issue |
| `HTTP Error 403` on TikTok | web extraction without impersonation | confirm `app_info=musical_ly` is present |
| `Unsupported URL` on a tiktok.com short link | short link hid a `/photo/` post | map to `TIKTOK_PHOTO_MSG`; retry at Image quality |
| `Unable to download webpage: HTTP Error 401` | login-gated (VK registered-only, X) | cookies, not a retry |
| `[Errno 101] Network is unreachable` | interface dropped | network path; partial kept, auto-resume |
| `HTTP Error 5xx` | origin overloaded | network path, exponential backoff |
| `Incomplete data received` / `IncompleteRead` | truncated transfer | network path; `--continue` resumes |
| `Postprocessing: … error` | ffmpeg pass failed | see the `video-ffmpeg` skill |
| `Process ID already exists` | stale registry after pause | cancel the id before resume (already done in `resumeJob`) |
| `ffmpeg-location … does not exist` | payload/init failure | `EngineFetcher` + `FFmpeg.init`, not download logic |
| `manifest mixes ABIs` | bad published manifest | re-run `build-engine-manifest.ps1` |
| `payload checksum mismatch` | corrupt CDN object or wrong manifest | re-publish payload + manifest together |

## Before changing app code, ask

- Does the latest yt-dlp release fix it? (most common yes)
- Is the failing URL still valid in a browser?
- Does it fail at `480` and `mp3` too, or only at merge qualities? (separates merge from extractor)
- Is the user on a VPN/datacenter IP? (YouTube/TikTok bot checks)
- Did the failure record a `failureKind` in History? That tells you which predicate fired.
