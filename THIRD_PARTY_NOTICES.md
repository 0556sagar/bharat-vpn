# Third-party notices

## OpenVPN 3 Android engine

BharatVPN links the Android JNI/native OpenVPN 3 Core client implementation from
[smhasnanmonir/openvpn](https://github.com/smhasnanmonir/openvpn), pinned as a
Git submodule at commit
`ad5d8f518506c4f856b9cafc77b343d9db9bfb70`. That source tree pins OpenVPN 3
Core at commit `10c6a56cb17fd015a2d24953c3c42145bbcdea58`.

The Android client and pinned OpenVPN Core revision are licensed under
AGPL-3.0-only. The complete corresponding source is present in the repository
and its recursively checked-out submodules. See [LICENSE](LICENSE) and the
submodule's own license and notices.

The native dependency build downloads checksum-pinned source archives for
mbedTLS, standalone Asio, fmt, JsonCpp and LZ4. Their respective license texts
and copyright notices are retained with their upstream source distributions.
