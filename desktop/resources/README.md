# Desktop app resources

## Windows: bundled VLC

Use the 64-bit portable VLC zip (not the installer) and copy the following into this directory:

```
desktop/resources/windows/vlc/
  libvlc.dll
  libvlccore.dll
  plugins/
```

Keep the `plugins` directory and all of its subdirectories intact.

The Compose Desktop plugin copies `resources/windows` into the packaged application
resources directory. At runtime the player looks for `vlc/` under
`compose.application.resources.dir`.

For 64-bit Windows, `desktop/resources/windows/vlc/` is the right location.
For ARM64 Windows, use `desktop/resources/windows-arm64/vlc/` instead.

The `vlc/` directory is ignored by Git because it contains large native binaries.
Do not place Linux VLC binaries here; Linux uses the system-installed VLC/libvlc,
and Phase 8 will package Linux using AppImage or a deb with `Depends: vlc`.
