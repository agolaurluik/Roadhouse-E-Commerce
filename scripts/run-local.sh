#!/usr/bin/env bash
set -euo pipefail

SESSION_NAME="roadhouse-local"

if ! command -v tmux >/dev/null 2>&1; then
  echo "tmux is required. Install with: sudo apt-get update && sudo apt-get install -y tmux"
  exit 1
fi

if tmux has-session -t "${SESSION_NAME}" 2>/dev/null; then
  echo "tmux session '${SESSION_NAME}' already exists. Attach with: tmux attach -t ${SESSION_NAME}"
  exit 0
fi

tmux new-session -d -s "${SESSION_NAME}" -n postgres "sudo service postgresql start; sudo service postgresql status; exec bash"
tmux new-window -t "${SESSION_NAME}" -n rabbitmq "sudo service rabbitmq-server start; sudo service rabbitmq-server status; exec bash"
tmux new-window -t "${SESSION_NAME}" -n mailpit "mailpit; exec bash"
tmux new-window -t "${SESSION_NAME}" -n backend "cd $(pwd)/backend && ./mvnw spring-boot:run; exec bash"
tmux new-window -t "${SESSION_NAME}" -n frontend "cd $(pwd)/frontend && npm run dev; exec bash"

tmux select-window -t "${SESSION_NAME}":backend

cat <<EOF
Started tmux session '${SESSION_NAME}'.
Attach with: tmux attach -t ${SESSION_NAME}
EOF
