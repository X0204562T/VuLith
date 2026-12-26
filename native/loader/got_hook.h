#pragma once

namespace vulith {
/// Redirects the `symbol` import (PLT/GOT) of every loaded ELF object whose path satisfies `match`.
/// Only the calling process is affected. Returns the number of slots rewritten.
int patch_imports(bool (*match)(const char* path), const char* symbol, void* replacement);
}  // namespace vulith
