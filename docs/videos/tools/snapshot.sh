#!/bin/sh
# Keeps and brings back Author's database between videos, so one video can be recorded again
# without recording those before it: snapshot.sh save|restore <name> [folder]
# A video starts where the one before it ended; record.sh saves a snapshot after each.
set -e
PROJECT="${COMPOSE_PROJECT_NAME:-esurvey-videos}"
ACTION="$1"; NAME="$2"; FOLDER="${3:-$(dirname "$0")/../work/snapshots}"
[ -n "$NAME" ] || { echo "usage: snapshot.sh save|restore <name> [folder]" >&2; exit 2; }
mkdir -p "$FOLDER"
case "$ACTION" in
  save)
    docker exec "$PROJECT-db-1" pg_dump -U survey -Fc author > "$FOLDER/$NAME.dump"
    ;;
  restore)
    [ -f "$FOLDER/$NAME.dump" ] || { echo "no snapshot $FOLDER/$NAME.dump" >&2; exit 1; }
    docker stop "$PROJECT-author-1" "$PROJECT-author-survey-1" > /dev/null
    docker exec -i "$PROJECT-db-1" pg_restore -U survey --clean --if-exists -d author < "$FOLDER/$NAME.dump"
    docker start "$PROJECT-author-survey-1" "$PROJECT-author-1" > /dev/null
    for port in 8085 8084; do
      tries=0
      until curl -fs -o /dev/null "http://localhost:$port/q/health/ready"; do
        tries=$((tries + 1)); [ "$tries" -lt 90 ] || { echo "port $port is not ready" >&2; exit 1; }
        sleep 2
      done
    done
    ;;
  *) echo "usage: snapshot.sh save|restore <name> [folder]" >&2; exit 2 ;;
esac
