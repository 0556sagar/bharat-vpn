cmake_minimum_required(VERSION 3.22.1)
project(BharatVPNNative LANGUAGES C CXX)

# Keep the upstream engine and its pinned OpenVPN 3 Core submodule untouched.
# The native project computes its own root so its dependency and patch paths
# remain relative to third_party/openvpn-engine.
set(OPENVPN_ENGINE_CMAKE
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/openvpn-engine/android/app/src/main/cpp")

if(NOT EXISTS "${OPENVPN_ENGINE_CMAKE}/CMakeLists.txt")
    message(FATAL_ERROR
        "OpenVPN native engine source is missing. Checkout submodules recursively.")
endif()


add_subdirectory("${OPENVPN_ENGINE_CMAKE}" "${CMAKE_CURRENT_BINARY_DIR}/openvpn-engine")

# BharatVPN compatibility: OpenVPN 3 Core 3.9 disables non-preferred data
# channel algorithms by default. Some VPN Gate relays are AES-CBC-only.
# Enable the Core's supported non-preferred data ciphers (e.g. AES-CBC) as a
# fallback. The server still selects the negotiated cipher; AEAD remains
# available and preferred when the relay supports it. This does NOT enable
# the separate legacy-algorithm switch (BF-CBC/DES remain disabled).
get_filename_component(OPENVPN_ENGINE_ANDROID_ROOT
    "${OPENVPN_ENGINE_CMAKE}/../../../.." ABSOLUTE)
set(OPENVPN3_CLIENT_HEADER
    "${OPENVPN_ENGINE_ANDROID_ROOT}/third_party/openvpn3/client/ovpncli.hpp")
if(NOT EXISTS "${OPENVPN3_CLIENT_HEADER}")
    message(FATAL_ERROR "Pinned OpenVPN 3 client header is missing: ${OPENVPN3_CLIENT_HEADER}")
endif()

file(READ "${OPENVPN3_CLIENT_HEADER}" OPENVPN3_CLIENT_HEADER_CONTENT)
set(OPENVPN3_CIPHER_FLAG_OLD "bool enableNonPreferredDCAlgorithms = false;")
set(OPENVPN3_CIPHER_FLAG_NEW "bool enableNonPreferredDCAlgorithms = true;")
string(FIND "${OPENVPN3_CLIENT_HEADER_CONTENT}"
    "${OPENVPN3_CIPHER_FLAG_OLD}" OPENVPN3_CIPHER_FLAG_POS)
if(OPENVPN3_CIPHER_FLAG_POS EQUAL -1)
    string(FIND "${OPENVPN3_CLIENT_HEADER_CONTENT}"
        "${OPENVPN3_CIPHER_FLAG_NEW}" OPENVPN3_CIPHER_FLAG_ALREADY_PATCHED)
    if(OPENVPN3_CIPHER_FLAG_ALREADY_PATCHED EQUAL -1)
        message(FATAL_ERROR
            "OpenVPN 3 cipher compatibility patch did not match the pinned ovpncli.hpp. "
            "Review enableNonPreferredDCAlgorithms before changing the Core revision.")
    endif()
endif()
if(NOT OPENVPN3_CIPHER_FLAG_POS EQUAL -1)
    string(REPLACE "${OPENVPN3_CIPHER_FLAG_OLD}"
        "${OPENVPN3_CIPHER_FLAG_NEW}"
        OPENVPN3_CLIENT_HEADER_CONTENT "${OPENVPN3_CLIENT_HEADER_CONTENT}")
endif()

set(OPENVPN3_COMPAT_INCLUDE "${CMAKE_CURRENT_BINARY_DIR}/bharatvpn-openvpn3-compat")
set(OPENVPN3_COMPAT_HEADER "${OPENVPN3_COMPAT_INCLUDE}/ovpncli.hpp")
file(MAKE_DIRECTORY "${OPENVPN3_COMPAT_INCLUDE}")
set(OPENVPN3_COMPAT_HEADER_WRITE TRUE)
if(EXISTS "${OPENVPN3_COMPAT_HEADER}")
    file(READ "${OPENVPN3_COMPAT_HEADER}" OPENVPN3_COMPAT_HEADER_EXISTING)
    if("${OPENVPN3_COMPAT_HEADER_EXISTING}" STREQUAL "${OPENVPN3_CLIENT_HEADER_CONTENT}")
        set(OPENVPN3_COMPAT_HEADER_WRITE FALSE)
    endif()
endif()
if(OPENVPN3_COMPAT_HEADER_WRITE)
    file(WRITE "${OPENVPN3_COMPAT_HEADER}" "${OPENVPN3_CLIENT_HEADER_CONTENT}")
endif()

if(TARGET nativevpn)
    target_include_directories(nativevpn BEFORE PRIVATE "${OPENVPN3_COMPAT_INCLUDE}")
else()
    message(FATAL_ERROR "OpenVPN engine did not define the expected nativevpn target.")
endif()

