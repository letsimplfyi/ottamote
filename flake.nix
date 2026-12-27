{
  description = "Ottamote — clean-room Android / Google TV remote development shell";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { self, nixpkgs }:
    let
      systems = [ "x86_64-linux" "aarch64-linux" "aarch64-darwin" ];
      lib = nixpkgs.lib;
      forAllSystems = lib.genAttrs systems;

      mkPkgs = system: import nixpkgs {
        inherit system;
        config.allowUnfree = true;
      };

      mkAndroidSdk = pkgs:
        let
          androidenv = pkgs.callPackage "${nixpkgs}/pkgs/development/mobile/androidenv/default.nix" {
            inherit pkgs;
            lib = pkgs.lib;
            licenseAccepted = true;
          };
        in
        (androidenv.composeAndroidPackages {
          platformVersions = [ "35" ];
          buildToolsVersions = [ "35.0.0" ];
          includeNDK = false;
          includeEmulator = false;
          includeSystemImages = false;
          includeCmake = false;
          includeSources = false;
        }).androidsdk;
    in
    {
      devShells = forAllSystems (system:
        let
          pkgs = mkPkgs system;
          androidSdk = mkAndroidSdk pkgs;
          androidHome = "${androidSdk}/libexec/android-sdk";
          aapt2 = "${androidHome}/build-tools/35.0.0/aapt2";
          ottamote-gradlew = pkgs.writeShellScriptBin "ottamote-gradlew" ''
            exec ./gradlew -Pandroid.aapt2FromMavenOverride="${aapt2}" "$@"
          '';
        in
        {
          default = pkgs.mkShell {
            packages = [
              pkgs.jdk17
              pkgs.git
              ottamote-gradlew
            ];

            JAVA_HOME = "${pkgs.jdk17}/lib/openjdk";
            ANDROID_HOME = androidHome;
            ANDROID_SDK_ROOT = androidHome;

            shellHook = ''
              echo "Ottamote dev shell ready — JDK 17, Android SDK 35"
              echo "Run 'ottamote-gradlew :app:testDebugUnitTest :app:assembleDebug' from the repo root."
            '';
          };
        });
    };
}
