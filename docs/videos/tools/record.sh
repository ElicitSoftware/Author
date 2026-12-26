#!/bin/sh
# Makes videos: speaks the narration, records the pictures, joins them.
#   record.sh            every video, in order
#   record.sh 6 7        only these; the snapshot of the video before the first is restored
# A video starts where the one before it ended, so a full run wants an Author with no survey
# (see ../README.md), and a snapshot of Author's database is kept after each video.
# WORK (default ../work) takes the takes and snapshots, PYTHON a Python with the packages of
# requirements.txt, KOKORO_MODEL the folder with the voice model (default ./model).
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="${WORK:-$HERE/../work}"
PYTHON="${PYTHON:-python3}"
BUILD="$HERE/../build"
SCRIPT="$HERE/../tutorial_scripts.md"
ORDER="1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17"

slug() {
  case "$1" in
    1) echo what-a-survey-is-made-of ;;  2) echo create-a-survey ;;
    3) echo steps-and-sections ;;        4) echo add-questions ;;
    5) echo lists-and-choice-questions ;; 6) echo show-rule ;;
    7) echo repeat-rule ;;               8) echo text-rule ;;
    9) echo preview ;;                   10) echo analysis-tags ;;
    11) echo reports ;;                  12) echo post-survey-actions ;;
    13) echo translations ;;             14) echo export ;;
    15) echo import-and-ai-draft ;;      16) echo delete-a-survey ;;
    17) echo manage-access ;;
    *) echo "there is no video $1" >&2; exit 2 ;;
  esac
}

mkdir -p "$WORK/snapshots" "$BUILD"
[ -d "$HERE/node_modules" ] || npm --prefix "$HERE" install --silent
if [ $# -gt 0 ]; then
  ORDER="$*"
  # Video 1 changes nothing, so video 2 starts from the same state as video 1.
  before=$(( $1 - 1 ))
  if [ "$1" -gt 2 ]; then
    "$HERE/snapshot.sh" restore "after-$(printf %02d "$before")" "$WORK/snapshots"
  fi
fi
failed=""
for n in $ORDER; do
  nn=$(printf %02d "$n")
  name="$nn-$(slug "$n")"
  "$PYTHON" "$HERE/narrate.py" "$SCRIPT" "$n" "$WORK/$nn"
  if node "$HERE/record.mjs" "$WORK" "$n"; then
    "$HERE/snapshot.sh" save "after-$nn" "$WORK/snapshots"
    "$PYTHON" "$HERE/assemble.py" "$WORK/$nn" "$BUILD/$name.mp4"
  else
    failed="$failed $n"
    echo "video $n failed; the videos after it start from its end, so the run stops here" >&2
    break
  fi
done
[ -z "$failed" ] || exit 1
