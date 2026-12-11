cmake_minimum_required(VERSION 3.22.1)
project(rama_abi_guard C)

# This minimal JNI marker intentionally makes the distributable APK arm64-v8a-only.
add_library(rama_abi_guard SHARED abi_guard.c)
