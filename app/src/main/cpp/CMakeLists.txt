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
