#pragma once

#if defined(PORTABLEKIT_ANDROID_APP)

#include <filesystem>
#include <optional>

namespace pure::android {

std::optional<std::filesystem::path> discovered_iso();

}

#endif