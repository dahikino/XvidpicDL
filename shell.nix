{ pkgs ? import <nixpkgs> {} }:

pkgs.mkShell {
  name = "android-dev-env";

  buildInputs = with pkgs; [
    # Java
    jdk17

    # Build tools
    gradle

    # Required libraries
    glibc
    zlib
    ncurses5
    stdenv.cc.cc

    # Utilities
    git
    which
    file
  ];

  shellHook = ''
    export ANDROID_HOME=$HOME/Android/Sdk
    export ANDROID_SDK_ROOT=$ANDROID_HOME
    export PATH=$ANDROID_HOME/emulator:$ANDROID_HOME/tools:$ANDROID_HOME/tools/bin:$ANDROID_HOME/platform-tools:$PATH

    # Fix for AAPT2 on NixOS
    export LD_LIBRARY_PATH=${pkgs.lib.makeLibraryPath [
      pkgs.stdenv.cc.cc.lib
      pkgs.zlib
      pkgs.ncurses5
    ]}:$LD_LIBRARY_PATH

    echo "========================================"
    echo "Android development environment loaded"
    echo "========================================"
    echo "ANDROID_HOME: $ANDROID_HOME"
    echo "Java: $(java -version 2>&1 | head -n 1)"
    echo ""
    echo "Pour compiler: ./gradlew assembleDebug"
    echo "========================================"
  '';
}
