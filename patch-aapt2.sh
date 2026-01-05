#!/usr/bin/env bash

# Script pour patcher AAPT2 sur NixOS

GRADLE_CACHE="$HOME/.gradle/caches"

echo "Recherche des binaires AAPT2..."

find "$GRADLE_CACHE" -type f -name "aapt2" 2>/dev/null | while read aapt2_path; do
    if file "$aapt2_path" | grep -q "ELF.*dynamically linked"; then
        echo "Patching: $aapt2_path"
        chmod +w "$aapt2_path"
        patchelf --set-interpreter "$(cat $NIX_CC/nix-support/dynamic-linker)" "$aapt2_path" 2>/dev/null || true
        chmod +x "$aapt2_path"
    fi
done

echo "Patching terminé!"
