#!/bin/bash
sudo apt-get update -q >/dev/null; sudo apt-get install -y -q xvfb mesa-utils mesa-vulkan-drivers libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 >/dev/null
chmod +x gradlew
Xvfb :99 -screen 0 1920x1080x24 +extension GLX +render -noreset & 
sleep 2; export LIBGL_ALWAYS_SOFTWARE=1; unset CI
DISPLAY=:99 glxinfo -B 2>&1 | grep -E 'version|renderer|rror' | head
try() {
  echo "== try $*"; env "$@" ./gradlew runClientGameTest --stacktrace > /tmp/run.log 2>&1 & p=$!
  while kill -0 $p 2>/dev/null; do
    if grep -q 'Failed to create backend OpenGL' /tmp/run.log; then
      grep -A2 -E 'BackendCreationException' /tmp/run.log | grep -v '^\s*at' | head; pkill -f KnotClient; pkill -f gametest; kill $p; wait $p; return 1; fi
    sleep 2; done
  wait $p; r=$?; cat /tmp/run.log; sudo apt-get install -y -q webp >/dev/null
  for f in $(find build/run -name '*.png' -path '*creenshots*' | sort); do cwebp -quiet -lossless "$f" -o /tmp/o.webp; echo "@@FILE $(basename $f .png)"; base64 -w 8000 /tmp/o.webp | sed 's/^/@@B /'; done; echo "== exit $r"; exit $r
}
try DISPLAY=:99 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_DRIVER=x11
try DISPLAY=:99 SDL_VIDEO_DRIVER=x11 MESA_GL_VERSION_OVERRIDE=4.6
exit 1
