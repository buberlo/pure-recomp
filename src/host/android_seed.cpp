#if defined(PORTABLEKIT_ANDROID_APP)

#include "android_seed.hpp"
#include "install/installer.hpp"
#include "install/user_data.hpp"
#include "profile.hpp"

#include <SDL3/SDL.h>

#include <filesystem>
#include <optional>
#include <string>
#include <string_view>
#include <vector>

namespace pure::android {
namespace {

constexpr std::string_view kDiscId = "UCUS-98612";

bool matches_disc(const std::filesystem::path &path) {
    const std::string name = path.filename().string();
    if (name.size() < 4 || path.extension() != ".iso") return false;
    std::string upper = name;
    for (char &c : upper) {
        if (c >= 'a' && c <= 'z') c = static_cast<char>(c - 'a' + 'A');
    }
    return upper.find("UCUS98612") != std::string::npos || upper.find("UCUS-98612") != std::string::npos;
}

std::vector<std::filesystem::path> search_roots() {
    std::vector<std::filesystem::path> roots;
    if (const char *psp = SDL_GetAndroidExternalStoragePath(); psp != nullptr && *psp != '\0')
        roots.emplace_back(std::filesystem::path(psp) / "PSP");
    roots.emplace_back("/sdcard/PSP");
    roots.emplace_back("/storage/emulated/0/PSP");
    if (const char *storage = SDL_GetAndroidInternalStoragePath(); storage != nullptr && *storage != '\0')
        roots.emplace_back(std::filesystem::path(storage) / "PSP");
    return roots;
}

std::filesystem::path find_iso() {
    const std::vector<std::filesystem::path> subdirs = {"ISO", "GAME", "isos", ""};
    for (const auto &root : search_roots()) {
        std::error_code ec;
        if (!std::filesystem::exists(root, ec)) continue;
        for (const auto &sub : subdirs) {
            const std::filesystem::path folder = sub.empty() ? root : root / sub;
            if (!std::filesystem::is_directory(folder, ec)) continue;
            for (const auto &entry : std::filesystem::directory_iterator(folder, ec)) {
                if (!entry.is_regular_file(ec)) continue;
                if (matches_disc(entry.path())) return entry.path();
            }
        }
    }
    return {};
}

} // namespace

void seed_default_settings() {
    std::error_code ec;
    const std::filesystem::path data_dir = portablekit::install::user_data_directory();
    const std::filesystem::path settings_path = data_dir / portablekit::install::kSettingsFile;
    if (std::filesystem::exists(settings_path, ec)) return;
    portablekit::install::SettingsEntries entries;
    entries["video.internal_scale"] = "2";
    entries["video.frame_rate"] = "60";
    entries["video.frame_rate_auto"] = "0";
    entries["game.sixty_fps"] = "1";
    entries["game.texture_detail"] = "0";
    portablekit::install::write_settings_file(data_dir, entries);
}

std::optional<std::filesystem::path> discovered_iso() {
    namespace install = portablekit::install;
    if (install::find_installation(install::user_data_directory())) return std::nullopt;
    const std::filesystem::path iso = find_iso();
    if (iso.empty()) return std::nullopt;
    return iso;
}

} // namespace pure::android

#endif