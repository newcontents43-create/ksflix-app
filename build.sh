#!/usr/bin/env bash
set -e

MODE="${1:-termux}"
OUT_DIR="${OUT_DIR:-./dist}"
mkdir -p "$OUT_DIR"

if [ "$MODE" = "termux" ]; then
    echo ">>> [TERMUX MODE] Building KSFlix APK..."
    AAPT2_ARG=""
    if [ -n "$PREFIX" ] && [ -x "$PREFIX/bin/aapt2" ]; then
        echo ">>> Using Termux aapt2: $PREFIX/bin/aapt2"
        AAPT2_ARG="-Pandroid.aapt2FromMavenOverride=$PREFIX/bin/aapt2"
    elif command -v aapt2 >/dev/null 2>&1; then
        AAPT2_BIN="$(command -v aapt2)"
        echo ">>> Using system aapt2: $AAPT2_BIN"
        AAPT2_ARG="-Pandroid.aapt2FromMavenOverride=$AAPT2_BIN"
    fi

    BUILD_TYPE="${2:-debug}"
    if [ "$BUILD_TYPE" = "release" ]; then
        gradle assembleRelease $AAPT2_ARG --no-daemon
        cp app/build/outputs/apk/release/app-release.apk "$OUT_DIR/KSFlix-release.apk"
        echo ">>> DONE! Release APK ready at: $OUT_DIR/KSFlix-release.apk"
    else
        gradle assembleDebug $AAPT2_ARG --no-daemon
        cp app/build/outputs/apk/debug/app-debug.apk "$OUT_DIR/KSFlix-debug.apk"
        echo ">>> DONE! Debug APK ready at: $OUT_DIR/KSFlix-debug.apk"
    fi

elif [ "$MODE" = "ci" ]; then
    echo ">>> [CI MODE] Pushing changes to GitHub..."
    git add -A
    if ! git diff --cached --quiet; then
        git commit -m "${2:-chore: build update}"
    fi
    git push origin main

    echo ">>> Waiting for GitHub Actions run to register..."
    sleep 6
    RUN_ID=$(gh run list --limit 1 --json databaseId --jq '.[0].databaseId')
    echo ">>> Watching Run ID: $RUN_ID"
    gh run watch "$RUN_ID" --exit-status

    echo ">>> Downloading Release APK to $OUT_DIR ..."
    rm -f "$OUT_DIR"/*.apk
    gh run download "$RUN_ID" -n app-release-apk --dir "$OUT_DIR"
    echo ">>> DONE! Release APK ready at: $OUT_DIR/app-release.apk"

elif [ "$MODE" = "local" ]; then
    gradle assembleRelease --no-daemon
    cp app/build/outputs/apk/release/app-release.apk "$OUT_DIR/KSFlix-release.apk"
    echo ">>> DONE! Local Release APK ready at: $OUT_DIR/KSFlix-release.apk"
else
    echo "Usage: ./build.sh [termux|local|ci] [debug|release|commit-msg]"
    exit 1
fi
