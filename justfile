native_target := "native/target/debug/libwaylandcraft.so"

# Build native library and run the full mod stack in dev
run: native
    ./gradlew :core:runClient

# Build only the native library
native:
    cargo build --manifest-path native/Cargo.toml

# Build all Java mods
build: native
    ./gradlew build

# Build a specific subproject (e.g. `just build-mod wm`)
build-mod mod: native
    ./gradlew :{{mod}}:build

# Run tests
test:
    ./gradlew test

# Clean all build artefacts
clean:
    ./gradlew clean
    cargo clean --manifest-path native/Cargo.toml

# Build native in release mode and all mods
release:
    cargo build --release --manifest-path native/Cargo.toml
    ./gradlew build -PnativeTarget=release
