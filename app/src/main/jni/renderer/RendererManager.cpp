#include "RendererManager.h"

#include <cctype>
#include <cstring>
#include <string>

namespace sj {
namespace renderer {
namespace {

const Config kRenderers[] = {
    {"krypton", Backend::KRYPTON, 3, false},
    {"opengles2", Backend::GL4ES, 2, false},
    {"mobileglues", Backend::MOBILEGLUES, 3, false},
    {"opengles3_desktopgl_zink_kopper", Backend::KOPPER_ZINK, 3, true},
    {"gallium_virgl", Backend::VIRGL, 0, false},
    {"gallium_freedreno", Backend::FREEDRENO, 0, false},
    {"gallium_panfrost", Backend::PANFROST, 0, false},
    {"angle", Backend::ANGLE, 3, true},
    {"software", Backend::SOFTWARE, 2, false}
};

std::string normalize(const char* value) {
    std::string id = value ? value : "";
    for (char& c : id) {
        c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    }

    if (id == "kopper zink" || id == "zink") {
        return "opengles3_desktopgl_zink_kopper";
    }
    if (id == "virglrenderer" || id == "virgl") return "gallium_virgl";
    if (id == "freedreno (adreno gpu)" || id == "freedreno") return "gallium_freedreno";
    if (id == "panfrost (mali gpu)" || id == "panfrost") return "gallium_panfrost";
    if (id == "krypton wrapper") return "krypton";
    if (id == "gl4es") return "opengles2";
    if (id == "mobile glues") return "mobileglues";
    return id;
}

} // namespace

bool resolve(const char* rendererId, Config* outConfig) {
    if (outConfig == nullptr || rendererId == nullptr) return false;

    const std::string id = normalize(rendererId);
    for (const Config& config : kRenderers) {
        if (id == config.id) {
            *outConfig = config;
            return true;
        }
    }
    return false;
}

const char* backendName(Backend backend) {
    switch (backend) {
        case Backend::KRYPTON: return "Krypton Wrapper";
        case Backend::GL4ES: return "GL4ES";
        case Backend::MOBILEGLUES: return "MobileGlues";
        case Backend::KOPPER_ZINK: return "Kopper Zink";
        case Backend::VIRGL: return "VirGLRenderer";
        case Backend::FREEDRENO: return "Freedreno";
        case Backend::PANFROST: return "Panfrost";
        case Backend::ANGLE: return "ANGLE";
        case Backend::SOFTWARE: return "Legacy Software";
        default: return "Unknown";
    }
}

} // namespace renderer
} // namespace sj
