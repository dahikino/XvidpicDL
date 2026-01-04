{ pkgs ? import <nixpkgs> {
    system = "x86_64-linux";
    config.allowUnfree = true;
  }
}:

(pkgs.buildFHSEnv {
  name = "android-studio-fhs";

  targetPkgs = pkgs: with pkgs; [
    # Android Studio
    android-studio

    # JDK
    jdk17

    # Build tools
    gradle
    git

    # Core system libraries
    glibc
    stdenv.cc.cc
    zlib
    ncurses5

    # Graphics libraries
    libglvnd
    mesa
    libGL
    libGLU
    vulkan-loader

    # X11 and Wayland
    xorg.libX11
    xorg.libXext
    xorg.libXi
    xorg.libXrender
    xorg.libXtst
    xorg.libXxf86vm
    xorg.libxcb
    libxkbcommon
    wayland

    # GTK and UI
    gtk3
    glib
    cairo
    pango
    atk
    gdk-pixbuf

    # Audio
    alsa-lib
    pulseaudio

    # Fonts and rendering
    fontconfig
    freetype

    # Crypto and security
    openssl
    nss
    nspr

    # Other essential libs
    dbus
    expat
    libxml2
    libxslt
    cups

    # ADB and platform tools
    android-tools

    # Utilities
    which
    file
    unzip
    findutils
    coreutils
    procps
    util-linux
    patchelf
    autoPatchelfHook
  ];

  multiPkgs = pkgs: with pkgs; [
    # 32-bit libraries for Android emulator
    zlib
    ncurses5
    libglvnd
    libGL
  ];

  runScript = "bash";

  profile = ''
    # Android SDK paths
    export ANDROID_HOME=$HOME/Android/Sdk
    export ANDROID_SDK_ROOT=$ANDROID_HOME
    export ANDROID_USER_HOME=$HOME/.android

    # Add Android tools to PATH
    export PATH=$ANDROID_HOME/emulator:$ANDROID_HOME/tools:$ANDROID_HOME/tools/bin:$ANDROID_HOME/platform-tools:$PATH

    # Java
    export JAVA_HOME=${pkgs.jdk17}

    # Library path for native libs
    export LD_LIBRARY_PATH=${pkgs.lib.makeLibraryPath [
      pkgs.stdenv.cc.cc
      pkgs.zlib
      pkgs.libglvnd
      pkgs.mesa
      pkgs.vulkan-loader
      pkgs.xorg.libX11
      pkgs.xorg.libXext
      pkgs.xorg.libXi
    ]}:$LD_LIBRARY_PATH

    # Gradle
    export GRADLE_USER_HOME=$HOME/.gradle

    # Fix for crashes
    export _JAVA_OPTIONS="-Dawt.useSystemAAFontSettings=lcd -Dsun.java2d.renderer=sun.java2d.marlin.MarlinRenderingEngine"

    # Wayland support (if needed)
    export _JAVA_AWT_WM_NONREPARENTING=1

    echo "Android Studio FHS environment loaded"
    echo "Java: $(java -version 2>&1 | head -n 1)"
    echo "Android SDK: $ANDROID_HOME"
    echo ""
    echo "Run 'android-studio' to launch Android Studio"
  '';
})
