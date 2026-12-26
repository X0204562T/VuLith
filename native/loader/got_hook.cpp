#include "got_hook.h"

#include <elf.h>
#include <link.h>
#include <sys/mman.h>
#include <unistd.h>

#include <cstdint>
#include <cstdio>
#include <cstring>

namespace vulith {
namespace {

#if defined(__aarch64__)
constexpr uint32_t kJumpSlot = R_AARCH64_JUMP_SLOT;
constexpr uint32_t kGlobDat = R_AARCH64_GLOB_DAT;
#elif defined(__x86_64__)  // host tests only
constexpr uint32_t kJumpSlot = R_X86_64_JUMP_SLOT;
constexpr uint32_t kGlobDat = R_X86_64_GLOB_DAT;
#else
#error "unsupported architecture"
#endif

struct Request {
    bool (*match)(const char*);
    const char* symbol;
    void* replacement;
    int patched;
};

int protection_of(uintptr_t address) {
    FILE* maps = fopen("/proc/self/maps", "re");
    if (!maps) return -1;
    char line[1024];
    int protection = -1;
    while (fgets(line, sizeof line, maps)) {
        unsigned long long start = 0, end = 0;
        char perms[5] = {};
        if (sscanf(line, "%llx-%llx %4s", &start, &end, perms) != 3) continue;
        if (address >= start && address < end) {
            protection = (perms[0] == 'r' ? PROT_READ : 0) | (perms[1] == 'w' ? PROT_WRITE : 0) |
                         (perms[2] == 'x' ? PROT_EXEC : 0);
            break;
        }
    }
    fclose(maps);
    return protection;
}

// The GOT is usually read-only after relocation (RELRO), so restore whatever protection it had.
bool write_slot(void** slot, void* value) {
    const auto address = reinterpret_cast<uintptr_t>(slot);
    const int protection = protection_of(address);
    if (protection < 0) return false;
    const auto page = static_cast<uintptr_t>(sysconf(_SC_PAGESIZE));
    void* base = reinterpret_cast<void*>(address & ~(page - 1));
    const bool locked = !(protection & PROT_WRITE);
    if (locked && mprotect(base, page, protection | PROT_WRITE) != 0) return false;
    __atomic_store_n(slot, value, __ATOMIC_SEQ_CST);
    if (locked) mprotect(base, page, protection);
    return true;
}

// Runs under the linker's own lock (dl_iterate_phdr), which also serialises concurrent patching.
int visit(dl_phdr_info* info, size_t, void* data) {
    auto* request = static_cast<Request*>(data);
    if (!info->dlpi_name || !request->match(info->dlpi_name)) return 0;

    const ElfW(Dyn)* dynamic = nullptr;
    for (int i = 0; i < info->dlpi_phnum; ++i) {
        if (info->dlpi_phdr[i].p_type == PT_DYNAMIC) {
            dynamic = reinterpret_cast<const ElfW(Dyn)*>(info->dlpi_addr + info->dlpi_phdr[i].p_vaddr);
        }
    }
    if (!dynamic) return 0;

    // Bionic keeps d_ptr as link-time offsets; glibc rewrites them to absolute addresses.
    auto absolute = [info](ElfW(Addr) p) -> uintptr_t {
        return p < info->dlpi_addr ? info->dlpi_addr + p : p;
    };
    const ElfW(Sym)* symbols = nullptr;
    const char* strings = nullptr;
    const ElfW(Rela)* plt = nullptr;
    const ElfW(Rela)* rela = nullptr;
    size_t plt_bytes = 0, rela_bytes = 0;
    for (; dynamic->d_tag != DT_NULL; ++dynamic) {
        switch (dynamic->d_tag) {
            case DT_SYMTAB: symbols = reinterpret_cast<const ElfW(Sym)*>(absolute(dynamic->d_un.d_ptr)); break;
            case DT_STRTAB: strings = reinterpret_cast<const char*>(absolute(dynamic->d_un.d_ptr)); break;
            case DT_JMPREL: plt = reinterpret_cast<const ElfW(Rela)*>(absolute(dynamic->d_un.d_ptr)); break;
            case DT_PLTRELSZ: plt_bytes = dynamic->d_un.d_val; break;
            case DT_RELA: rela = reinterpret_cast<const ElfW(Rela)*>(absolute(dynamic->d_un.d_ptr)); break;
            case DT_RELASZ: rela_bytes = dynamic->d_un.d_val; break;
            default: break;
        }
    }
    if (!symbols || !strings) return 0;

    auto patch = [&](const ElfW(Rela)* table, size_t bytes) {
        for (size_t i = 0; table && i < bytes / sizeof(ElfW(Rela)); ++i) {
            const auto type = ELF64_R_TYPE(table[i].r_info);
            if (type != kJumpSlot && type != kGlobDat) continue;
            const char* name = strings + symbols[ELF64_R_SYM(table[i].r_info)].st_name;
            if (strcmp(name, request->symbol) != 0) continue;
            void** slot = reinterpret_cast<void**>(info->dlpi_addr + table[i].r_offset);
            if (*slot != request->replacement && write_slot(slot, request->replacement)) ++request->patched;
        }
    };
    patch(plt, plt_bytes);
    patch(rela, rela_bytes);
    return 0;
}

}  // namespace

int patch_imports(bool (*match)(const char*), const char* symbol, void* replacement) {
    Request request{match, symbol, replacement, 0};
    dl_iterate_phdr(visit, &request);
    return request.patched;
}

}  // namespace vulith
