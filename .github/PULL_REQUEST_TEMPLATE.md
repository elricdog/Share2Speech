# Pull request

Thanks for contributing to Share2Speech!

**Describe what you changed and why** (a sentence or two is fine). Link the issue if there is one:
`Fixes #123` / `Relates to #123`.

## Type of change

- [ ] Bug fix (behaviour that was wrong)
- [ ] New feature
- [ ] Documentation only
- [ ] Build / CI / tooling
- [ ] Refactor (no behaviour change)

## Invariants

Share2Speech has behaviour that exists on purpose ([`AGENTS.md`](../AGENTS.md) §2). Confirm you
did not break any:

- [ ] A valid shared text is still read **automatically**, with no user tap — including when it
      arrives before the engine finished initialising
- [ ] One request = one reading: first utterance `QUEUE_FLUSH`, fragments of the *same* long text
      chained with `QUEUE_ADD`
- [ ] No duplicate readings (`singleTask` + `configChanges` + 3 s dedupe window intact)
- [ ] Language order intact: `ca-ES` → `es-ES` → `en-US` → device locale → `en`
- [ ] No new permission, no network code, no analytics, no new dependency (or a written
      justification in `AI_PROJECT_CONTEXT.md` §9.1)
- [ ] `<queries>` with `android.intent.action.TTS_SERVICE` still in the manifest
- [ ] `shutdown()` only in `onDestroy()`, `stop()` only in `onStop()`
- [ ] No blocking work on the main thread
- [ ] Speech-to-text still runs entirely on-device (no audio uploaded), and the one-time Vosk
      model download remains the only network use
- [ ] Exported audio still leaves the device only through an explicit user share
- [ ] `values/`, `values-en/` and `values-es/` `strings.xml` still hold the same keys

## Validation

Paste the output (or just say "all green"):

```
./gradlew :app:assembleDebug      # expected: BUILD SUCCESSFUL
./gradlew :app:testDebugUnitTest  # expected: 33 tests, 0 failures
./gradlew :app:lintDebug          # expected: 0 errors
./gradlew :app:assembleRelease    # expected: BUILD SUCCESSFUL
```

- [ ] Those four tasks pass on my machine
- [ ] I re-ran the manual test cases affected by my change
      ([README.ca.md §9](../README.ca.md#9-pla-de-proves-i-verificació))
- [ ] Tests added for new pure logic (or the change is not testable on the JVM — say why)
- [ ] Documentation updated (`README.md` / `README.ca.md` / `AI_PROJECT_CONTEXT.md`) when
      behaviour, versions or architecture changed

## Notes for the reviewer

Anything unusual: an engine-specific quirk you found, a device you had to test on, a trade-off you
deliberately made.
