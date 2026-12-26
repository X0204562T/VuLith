#!/usr/bin/env bash
# Tests that need no Android device: the GOT patcher and the module control script.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
g++ -std=c++20 -Wall -Wextra -shared -fPIC -Wl,-z,relro,-z,now tests/got_hook_target.cpp -o "$out/libgot_target.so"
g++ -std=c++20 -Wall -Wextra -Inative/loader tests/got_hook_test.cpp native/loader/got_hook.cpp -o "$out/got_test" -ldl
"$out/got_test" "$out/libgot_target.so"
sh tests/vulithctl_test.sh
for script in module/*.sh tests/*.sh; do sh -n "$script"; done
echo "host tests passed"
