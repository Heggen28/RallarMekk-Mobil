#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SQUEEZELITE_SHA="8c9e25c754a5ad44fb6d7fc0354dd14fba2bc9ea"
WORK_DIR="${RUNNER_TEMP:-/tmp}/squeezelite-src"
OUT_DIR="$REPO_ROOT/app/src/main/jniLibs/arm64-v8a"
OUT_SO="$OUT_DIR/libsqueezelite.so"

echo "==> Installerer nødvendige native byggeverktøy..."
sudo apt-get update
sudo apt-get install -y \
  ninja-build cmake pkg-config libtool autoconf automake \
  lbzip2 xz-utils bzip2 python3 python3-pip make ccache binutils

MESON_OK=0
if command -v meson >/dev/null 2>&1; then
  MESON_VER="$(meson --version)"
  if python3 -c "import sys; v=tuple(int(x) for x in '$MESON_VER'.split('.')[:2]); sys.exit(0 if v >= (1, 2) else 1)"; then
    MESON_OK=1
  fi
fi
if [ "$MESON_OK" -ne 1 ]; then
  python3 -m pip install --user --upgrade meson || python3 -m pip install --user --break-system-packages --upgrade meson
  export PATH="$HOME/.local/bin:$PATH"
fi
echo "Meson-versjon: $(meson --version)"

SDK_ROOT="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
if [ ! -x "$SDKMANAGER" ]; then
  SDKMANAGER="$(command -v sdkmanager)"
fi
yes | "$SDKMANAGER" --licenses >/dev/null || true
test -f "$SDK_ROOT/licenses/android-sdk-license"
"$SDKMANAGER" "ndk;27.2.12479018"

NDK_HOME="$SDK_ROOT/ndk/27.2.12479018"
test -d "$NDK_HOME"

echo "==> Henter CDrummond/squeezelite ($SQUEEZELITE_SHA)..."
rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR"
git -C "$WORK_DIR" init
git -C "$WORK_DIR" remote add origin https://github.com/CDrummond/squeezelite.git
git -C "$WORK_DIR" fetch --depth 1 origin "$SQUEEZELITE_SHA"
git -C "$WORK_DIR" checkout --detach FETCH_HEAD

echo "==> Patcher upstream for AAudio SHARED + ALLOW_CAPTURE_BY_ALL + LocalRouter..."
python3 - "$WORK_DIR" <<'PYEOF'
import os
import sys

work = sys.argv[1]

def replace_exact(rel_path: str, old: str, new: str, label: str) -> None:
    full = os.path.join(work, rel_path)
    with open(full, "r", encoding="utf-8") as f:
        data = f.read().replace("\r\n", "\n")
    count = data.count(old)
    assert count == 1, f"[{label}] Forventet 1 treff i {rel_path}, fant {count}"
    updated = data.replace(old, new, 1)
    with open(full, "w", encoding="utf-8", newline="\n") as f:
        f.write(updated)
    print(f"  OK: {label} ({rel_path})")

# 1. FFmpeg HTTPS-URL
replace_exact(
    "android/python/build/libs.py",
    "'http://ffmpeg.org/releases/ffmpeg-7.1.1.tar.xz'",
    "'https://ffmpeg.org/releases/ffmpeg-7.1.1.tar.xz'",
    "libs.py ffmpeg https"
)

# 2. Robust download med curl User-Agent og retry
replace_exact(
    "android/python/build/download.py",
    '''def __download_one(url: str, path: str) -> None:
    print("download", url)
    urllib.request.urlretrieve(url, path)''',
    '''def __download_one(url: str, path: str) -> None:
    import time
    last_err = None
    for attempt in range(1, 4):
        try:
            print(f"download (forsøk {attempt}/3)", url)
            req = urllib.request.Request(url, headers={'User-Agent': 'curl/8.5.0'})
            with urllib.request.urlopen(req, timeout=90) as resp, open(path, 'wb') as out:
                while True:
                    chunk = resp.read(65536)
                    if not chunk:
                        break
                    out.write(chunk)
            return
        except Exception as exc:
            last_err = exc
            print(f"download-feil (forsøk {attempt}/3): {exc}")
            time.sleep(3)
    raise last_err''',
    "download.py retry + User-Agent"
)

# 3. libaaudio.h: setPerformanceMode + setAllowedCapturePolicy
replace_exact(
    "android/src/pa/hostapi/aaudio/libaaudio.h",
    "#endif",
    '''/* TRM Mobil: valgfrie API 26+/29+ buildere */
void LibAAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder* builder, int32_t mode);
void LibAAudioStreamBuilder_setAllowedCapturePolicy(AAudioStreamBuilder* builder, int32_t policy);

#endif''',
    "libaaudio.h declarations"
)

# 4. libaaudio.c: funksjonspekere, dlsym og wrappere
replace_exact(
    "android/src/pa/hostapi/aaudio/libaaudio.c",
    "static signature_I_PS       AAudioStream_getXRunCount_ptr = NULL;",
    '''static signature_I_PS       AAudioStream_getXRunCount_ptr = NULL;
static signature_V_PBI      AAudioStreamBuilder_setPerformanceMode_ptr = NULL;
static signature_V_PBI      AAudioStreamBuilder_setAllowedCapturePolicy_ptr = NULL;''',
    "libaaudio.c pointers"
)

replace_exact(
    "android/src/pa/hostapi/aaudio/libaaudio.c",
    '    AAudioStream_getXRunCount_ptr = (signature_I_PS)dlsym(aalib, "AAudioStream_getXRunCount");',
    '''    AAudioStream_getXRunCount_ptr = (signature_I_PS)dlsym(aalib, "AAudioStream_getXRunCount");
    AAudioStreamBuilder_setPerformanceMode_ptr = (signature_V_PBI)dlsym(aalib, "AAudioStreamBuilder_setPerformanceMode");
    AAudioStreamBuilder_setAllowedCapturePolicy_ptr = (signature_V_PBI)dlsym(aalib, "AAudioStreamBuilder_setAllowedCapturePolicy");''',
    "libaaudio.c dlsym"
)

libaaudio_c_path = os.path.join(work, "android/src/pa/hostapi/aaudio/libaaudio.c")
with open(libaaudio_c_path, "r", encoding="utf-8") as f:
    libaaudio_c = f.read().replace("\r\n", "\n")
assert "LibAAudioStreamBuilder_setAllowedCapturePolicy" not in libaaudio_c
libaaudio_c += '''

void LibAAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder* builder, int32_t mode) {
    if (AAudioStreamBuilder_setPerformanceMode_ptr) {
        (*AAudioStreamBuilder_setPerformanceMode_ptr)(builder, mode);
    }
}

void LibAAudioStreamBuilder_setAllowedCapturePolicy(AAudioStreamBuilder* builder, int32_t policy) {
    if (AAudioStreamBuilder_setAllowedCapturePolicy_ptr) {
        (*AAudioStreamBuilder_setAllowedCapturePolicy_ptr)(builder, policy);
    }
}
'''
with open(libaaudio_c_path, "w", encoding="utf-8", newline="\n") as f:
    f.write(libaaudio_c)
print("  OK: libaaudio.c wrappers")

# 5. pa_aaudio.c: AAUDIO_SHARING_MODE_SHARED + POWER_SAVING + ALLOW_CAPTURE_BY_ALL
replace_exact(
    "android/src/pa/hostapi/aaudio/pa_aaudio.c",
    '''        if (__ANDROID_API__>=26) {
            LibAAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_EXCLUSIVE);
        }
        if (__ANDROID_API__>=28) {
            LibAAudioStreamBuilder_setContentType(builder, AAUDIO_CONTENT_TYPE_MUSIC);
            LibAAudioStreamBuilder_setUsage(builder, AAUDIO_USAGE_MEDIA);
        }''',
    '''        if (__ANDROID_API__>=26) {
            LibAAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
            LibAAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_POWER_SAVING);
        }
        if (__ANDROID_API__>=28) {
            LibAAudioStreamBuilder_setContentType(builder, AAUDIO_CONTENT_TYPE_MUSIC);
            LibAAudioStreamBuilder_setUsage(builder, AAUDIO_USAGE_MEDIA);
        }
        LibAAudioStreamBuilder_setAllowedCapturePolicy(builder, 1 /* AAUDIO_ALLOW_CAPTURE_BY_ALL */);''',
    "pa_aaudio.c SHARED + ALLOW_CAPTURE_BY_ALL"
)

# 5b. pa_aaudio.c: håndter alle negative AAudio-feilkoder (TIMEOUT, DISCONNECTED, NO_SERVICE) ved BT-bytte
replace_exact(
    "android/src/pa/hostapi/aaudio/pa_aaudio.c",
    "    if (AAUDIO_ERROR_DISCONNECTED==error || (AAUDIO_ERROR_TIMEOUT==error && __ANDROID_API__==__ANDROID_API_R__)) {",
    "    if (error < 0) {",
    "pa_aaudio.c handle all negative AaudioErrorCallback errors"
)

# 5c. android.c: stopOutputNow() går helt til OUTPUT_OFF + lukker døende AAudio-strøm uten umiddelbar reopen
replace_exact(
    "android/src/android.c",
    '''JNIEXPORT jboolean JNICALL Java_org_lyrion_squeezelite_Library_stopOutputNow(JNIEnv * env, jobject jobj) {
\tbool stopped = false;
\tif (!obj) {
\t\treturn JNI_FALSE; // not started
\t}
\tmutex_lock(outputbuf->mutex);
\tif (output.state == OUTPUT_RUNNING) {
\t\toutput.state = OUTPUT_STOPPED;
\t\toutput.stop_time = gettime_ms();
\t\tstopped = true;
\t}
\tmutex_unlock(outputbuf->mutex);
\tif (stopped) {
\t\tsend_playback_state_to_app();
\t}
\treturn stopped ? JNI_TRUE : JNI_FALSE;
}''',
    '''JNIEXPORT jboolean JNICALL Java_org_lyrion_squeezelite_Library_stopOutputNow(JNIEnv * env, jobject jobj) {
\tbool stopped = false;
\tif (!obj) {
\t\treturn JNI_FALSE; // not started
\t}
\tmutex_lock(outputbuf->mutex);
\tif (output.state != OUTPUT_OFF) {
\t\tstopped = (output.state != OUTPUT_STOPPED && output.state != OUTPUT_OFF);
\t\toutput.state = OUTPUT_OFF;
\t\toutput.stop_time = gettime_ms();
\t\toutput.pa_reopen = true;
\t\twake_controller();
\t}
\tmutex_unlock(outputbuf->mutex);
\tif (stopped) {
\t\tsend_playback_state_to_app();
\t}
\treturn stopped ? JNI_TRUE : JNI_FALSE;
}''',
    "android.c stopOutputNow OUTPUT_OFF + pa_reopen"
)

# 5d. output_pa.c: sikker single-thread reopen, ingen 0ms pthread-spinn på Android, lukk feilet Pa_StartStream
replace_exact(
    "output_pa.c",
    '''static void *pa_monitor() {
\tbool output_off;

\tLOCK;

\tif (monitor_thread_running) {
\t\tLOG_DEBUG("monitor thread already running");
\t\tUNLOCK;
\t\treturn 0;
\t}

\tLOG_DEBUG("start monitor thread");

\tmonitor_thread_running = true;
\toutput_off = (output.state == OUTPUT_OFF);

\twhile (monitor_thread_running) {
\t\tif (output_off) {
\t\t\tif (output.state != OUTPUT_OFF) {
\t\t\t\tLOG_INFO("output on");
\t\t\t\tbreak;
\t\t\t}
\t\t} else {
\t\t\t// this is a hack to partially support hot plugging of devices
\t\t\t// we rely on terminating and reinitalising PA to get an updated list of devices and use name for output.device
#ifndef ANDROID
\t\t\tLOG_INFO("probing device %s", output.device);
\t\t\tPa_Terminate();
\t\t\tPa_Initialize();
\t\t\tpa.stream = NULL;
#endif
\t\t\tif (pa_device_id(output.device) != -1) {
\t\t\t\tLOG_INFO("device reopen");
\t\t\t\tbreak;
\t\t\t}
\t\t}

\t\tUNLOCK;
\t\tsleep(output_off ? 1 : 5);
\t\tLOCK;
\t}

\tLOG_DEBUG("end monitor thread");

\tmonitor_thread_running = false;
\tpa.stream = NULL;

\t_pa_open();

\tUNLOCK;

\treturn 0;
}''',
    '''static void *pa_monitor() {
\tbool output_off;

\tLOCK;

#ifndef ANDROID
\tif (monitor_thread_running) {
\t\tLOG_DEBUG("monitor thread already running");
\t\tUNLOCK;
\t\treturn 0;
\t}
\tmonitor_thread_running = true;
#endif

\tLOG_DEBUG("start monitor thread");

\toutput_off = (output.state == OUTPUT_OFF);

\twhile (monitor_thread_running && running) {
\t\tif (output_off) {
\t\t\tif (output.state != OUTPUT_OFF) {
\t\t\t\tLOG_INFO("output on");
\t\t\t\tbreak;
\t\t\t}
\t\t} else {
\t\t\t// this is a hack to partially support hot plugging of devices
\t\t\t// we rely on terminating and reinitalising PA to get an updated list of devices and use name for output.device
#ifndef ANDROID
\t\t\tLOG_INFO("probing device %s", output.device);
\t\t\tPa_Terminate();
\t\t\tPa_Initialize();
\t\t\tpa.stream = NULL;
\t\t\tif (pa_device_id(output.device) != -1) {
\t\t\t\tLOG_INFO("device reopen");
\t\t\t\tbreak;
\t\t\t}
#else
\t\t\tif (output.state == OUTPUT_OFF) {
\t\t\t\tLOG_INFO("output turned off while waiting for reopen");
\t\t\t\tbreak;
\t\t\t}
\t\t\tUNLOCK;
\t\t\tusleep(250000);
\t\t\tLOCK;
\t\t\tif (!monitor_thread_running || !running) {
\t\t\t\tbreak;
\t\t\t}
\t\t\tif (pa_device_id(output.device) != -1) {
\t\t\t\tLOG_INFO("device reopen");
\t\t\t\tbreak;
\t\t\t}
\t\t\tcontinue;
#endif
\t\t}

\t\tUNLOCK;
#ifdef ANDROID
\t\tusleep(25000);
#else
\t\tsleep(output_off ? 1 : 5);
#endif
\t\tLOCK;
\t}

\tLOG_DEBUG("end monitor thread");

\tmonitor_thread_running = false;
#ifdef ANDROID
\tif (running) {
\t\toutput.pa_reopen = true;
\t\twake_controller();
\t}
#else
\tpa.stream = NULL;
\t_pa_open();
#endif

\tUNLOCK;

\treturn 0;
}''',
    "output_pa.c pa_monitor android safe"
)

replace_exact(
    "output_pa.c",
    '''\t\tif ((err = Pa_StartStream(pa.stream)) != paNoError) {
\t\t\tLOG_WARN("error starting stream: %s", Pa_GetErrorText(err));
\t\t}

#ifndef PA18API
\t\tLOCK;
#endif
\t}

\tif (err && !monitor_thread_running) {
\t\tvis_stop();

\t\t// create a thread to check for output state change or device return
#if LINUX || OSX || FREEBSD
\t\tpthread_create(&monitor_thread, NULL, pa_monitor, NULL);
#endif''',
    '''\t\tif ((err = Pa_StartStream(pa.stream)) != paNoError) {
\t\t\tLOG_WARN("error starting stream: %s", Pa_GetErrorText(err));
#ifdef ANDROID
\t\t\tPaStream *failed_stream = pa.stream;
\t\t\tpa.stream = NULL;
\t\t\tPa_CloseStream(failed_stream);
#endif
\t\t}

#ifndef PA18API
\t\tLOCK;
#endif
#ifdef ANDROID
\t\tif (!err) {
\t\t\toutput.updated = gettime_ms();
\t\t}
#endif
\t}

\tif (err && !monitor_thread_running) {
\t\tvis_stop();

\t\t// create a thread to check for output state change or device return
#ifdef ANDROID
\t\tmonitor_thread_running = true;
\t\tif (pthread_create(&monitor_thread, NULL, pa_monitor, NULL) == 0) {
\t\t\tpthread_detach(monitor_thread);
\t\t} else {
\t\t\tmonitor_thread_running = false;
\t\t}
#elif LINUX || OSX || FREEBSD
\t\tpthread_create(&monitor_thread, NULL, pa_monitor, NULL);
#endif''',
    "output_pa.c close failed stream & detach monitor"
)

replace_exact(
    "output_pa.c",
    "\toutput.error_opening = !!err;",
    '''#ifdef ANDROID
\toutput.error_opening = (output.state != OUTPUT_OFF) && (err != paNoError);
#else
\toutput.error_opening = !!err;
#endif''',
    "output_pa.c error_opening only when not OUTPUT_OFF"
)

# 6a. slimproto.c: Loopback HTTP-port 9000 for LocalRouter
slim_path = os.path.join(work, "slimproto.c")
with open(slim_path, "r", encoding="utf-8") as f:
    slim = f.read().replace("\r\n", "\n")

old_ip_zero = "\t\t\tif (ip == 0) ip = slimproto_ip;"
if old_ip_zero + " " in slim:
    old_ip_zero = old_ip_zero + " "
assert slim.count(old_ip_zero) == 1, "slimproto.c ip == 0 not unique"
slim = slim.replace(
    old_ip_zero,
    '''\t\t\tif (ip == 0) {
\t\t\t\tip = slimproto_ip;
#ifdef ANDROID
\t\t\t\tif (slimproto_ip == htonl(0x7f000001U)) {
\t\t\t\t\tport = htons(9000);
\t\t\t\t}
#endif
\t\t\t}''',
    1
)
with open(slim_path, "w", encoding="utf-8", newline="\n") as f:
    f.write(slim)
print("  OK: slimproto.c loopback port 9000")

# 6b. slimproto.c: Undertrykk ,loc i HELO på Android
replace_exact(
    "slimproto.c",
    '''\t\t\tif (our_addr.sin_addr.s_addr == serv_addr.sin_addr.s_addr) {
\t\t\t\tLOG_INFO("local player");
\t\t\t\tstrcat(var_cap, ",loc");
\t\t\t}''',
    '''#ifndef ANDROID
\t\t\tif (our_addr.sin_addr.s_addr == serv_addr.sin_addr.s_addr) {
\t\t\t\tLOG_INFO("local player");
\t\t\t\tstrcat(var_cap, ",loc");
\t\t\t}
#endif''',
    "slimproto.c suppress ,loc on Android"
)

# 6c. slimproto.c: Bekreft ekte serverpakke før connectionStateChanged & unngå 100ms spin-loop
replace_exact(
    "slimproto.c",
    '''static void slimproto_run() {
\tstatic u8_t buffer[MAXBUF];
\tint  expect = 0;
\tint  got    = 0;
\tu32_t now;
\tstatic u32_t last = 0;
\tevent_handle ehandles[2];
\tint timeouts = 0;''',
    '''static void slimproto_run(const char *server_ip_str, bool *got_packet_out) {
\tstatic u8_t buffer[MAXBUF];
\tint  expect = 0;
\tint  got    = 0;
\tu32_t now;
\tstatic u32_t last = 0;
\tevent_handle ehandles[2];
\tint timeouts = 0;
\t*got_packet_out = false;''',
    "slimproto_run signature"
)

replace_exact(
    "slimproto.c",
    '''\t\t\t\t\tif (expect == 0) {
\t\t\t\t\t\tprocess(buffer, got);
\t\t\t\t\t\tgot = 0;
\t\t\t\t\t}''',
    '''\t\t\t\t\tif (expect == 0) {
\t\t\t\t\t\tif (!*got_packet_out) {
\t\t\t\t\t\t\t*got_packet_out = true;
#ifdef ANDROID
\t\t\t\t\t\t\tif (server_ip_str) send_connection_state_to_app(server_ip_str);
#endif
\t\t\t\t\t\t}
\t\t\t\t\t\tprocess(buffer, got);
\t\t\t\t\t\tgot = 0;
\t\t\t\t\t}''',
    "slimproto_run first packet notification"
)

replace_exact(
    "slimproto.c",
    '''\t\t\t\tLOG_INFO("unable to connect to server %u", failed_connect);
\t\t\t\tsleep(5);''',
    '''\t\t\t\tLOG_INFO("unable to connect to server %u", failed_connect);
\t\t\t\tfor (int _w = 0; _w < 50 && running; ++_w) usleep(100000);''',
    "slimproto connect retry interruptible"
)

replace_exact(
    "slimproto.c",
    '''#ifdef ANDROID
\t\t\tsend_connection_state_to_app(get_ip_str(&serv_addr));
#endif
\t\t\tif (reconnect && (resend_stms || resend_stmd)) {
\t\t\t\tresend_at = gettime_ms() + 1500;
\t\t\t}
\t\t\tslimproto_run();
#ifdef ANDROID
\t\t\tsend_connection_state_to_app("");
#endif
\t\t\t// sent but not acknowledged by the server: send them again after the reconnect (not to another server)
\t\t\tresend_stms = stms_unacked && !new_server;
\t\t\tresend_stmd = stmd_unacked && !new_server;
\t\t\tstms_unacked = stmd_unacked = false;
\t\t\tresend_at = 0;
\t\t\tif (resend_stms || resend_stmd) {
\t\t\t\tLOG_APP("connection dropped before LMS acknowledged %s%s", resend_stms ? "STMs " : "", resend_stmd ? "STMd" : "");
\t\t\t}

\t\t\tif (!reconnect) {
\t\t\t\treconnect = true;
\t\t\t}

\t\t\tusleep(100000);''',
    '''\t\t\tif (reconnect && (resend_stms || resend_stmd)) {
\t\t\t\tresend_at = gettime_ms() + 1500;
\t\t\t}
\t\t\tbool got_server_packet = false;
\t\t\tslimproto_run(get_ip_str(&serv_addr), &got_server_packet);
\t\t\tif (got_server_packet) {
#ifdef ANDROID
\t\t\t\tsend_connection_state_to_app("");
#endif
\t\t\t\t// sent but not acknowledged by the server: send them again after the reconnect (not to another server)
\t\t\t\tresend_stms = stms_unacked && !new_server;
\t\t\t\tresend_stmd = stmd_unacked && !new_server;
\t\t\t\tstms_unacked = stmd_unacked = false;
\t\t\t\tresend_at = 0;
\t\t\t\tif (resend_stms || resend_stmd) {
\t\t\t\t\tLOG_APP("connection dropped before LMS acknowledged %s%s", resend_stms ? "STMs " : "", resend_stmd ? "STMd" : "");
\t\t\t\t}

\t\t\t\tif (!reconnect) {
\t\t\t\t\treconnect = true;
\t\t\t\t}

\t\t\t\tusleep(100000);
\t\t\t} else {
\t\t\t\tstms_unacked = stmd_unacked = false;
\t\t\t\tresend_at = 0;
\t\t\t\tfor (int _w = 0; _w < 15 && running; ++_w) usleep(100000);
\t\t\t}''',
    "slimproto loop no premature connected or spin"
)

# 6d. slimproto.c: nullstill pa_reopen før _pa_open(), lukk strøm på idle_to, og selvhelbredende AAudio-vakt
replace_exact(
    "slimproto.c",
    '''#if PORTAUDIO
\t\t\tif (output.pa_reopen) {
#ifdef ANDROID
\t\t\t\t/* Pre-set state so _pa_open() opens device directly instead of
\t\t\t\t   creating a monitor thread when both pa_reopen and _start_output are set */
\t\t\t\tif (_start_output && (output.state == OUTPUT_STOPPED || output.state == OUTPUT_OFF)) {
\t\t\t\t\toutput.state = OUTPUT_BUFFER;
\t\t\t\t}
#endif
\t\t\t\t_pa_open();
\t\t\t\toutput.pa_reopen = false;
\t\t\t}
#endif''',
    '''#if PORTAUDIO
\t\t\tif (output.pa_reopen) {
#ifdef ANDROID
\t\t\t\t/* Pre-set state so _pa_open() opens device directly instead of
\t\t\t\t   creating a monitor thread when both pa_reopen and _start_output are set */
\t\t\t\tif (_start_output && (output.state == OUTPUT_STOPPED || output.state == OUTPUT_OFF)) {
\t\t\t\t\toutput.state = OUTPUT_BUFFER;
\t\t\t\t}
#endif
\t\t\t\toutput.pa_reopen = false;
\t\t\t\t_pa_open();
\t\t\t}
#endif''',
    "slimproto.c clear pa_reopen before _pa_open"
)

replace_exact(
    "slimproto.c",
    '''\t\t\tif (output.state == OUTPUT_STOPPED && output.idle_to && (now - output.stop_time > output.idle_to)) {
\t\t\t\toutput.state = OUTPUT_OFF;
\t\t\t\tLOG_DEBUG("output timeout");
\t\t\t}''',
    '''\t\t\tif (output.state == OUTPUT_STOPPED && output.idle_to && (now - output.stop_time > output.idle_to)) {
\t\t\t\toutput.state = OUTPUT_OFF;
\t\t\t\tLOG_DEBUG("output timeout");
#if PORTAUDIO && defined(ANDROID)
\t\t\t\toutput.pa_reopen = true;
\t\t\t\twake_controller();
#endif
\t\t\t}
#if PORTAUDIO && defined(ANDROID)
\t\t\tif (output.state == OUTPUT_RUNNING && !output.error_opening && output.updated && (now - output.updated > 1500) && (now >= output.updated)) {
\t\t\t\tLOG_WARN("output callback stalled >1500ms while RUNNING, forcing reopen");
\t\t\t\toutput.updated = now;
\t\t\t\toutput.pa_reopen = true;
\t\t\t\twake_controller();
\t\t\t}
#endif''',
    "slimproto.c idle_to pa_reopen and AAudio stall watchdog"
)
PYEOF

echo "==> Kompilerer Squeezelite (arm64-v8a, uten libssl)..."
chmod +x "$WORK_DIR/android/build.py" "$WORK_DIR/android/pkg-config.sh"
mkdir -p "$WORK_DIR/android/build"
cd "$WORK_DIR/android/build"
python3 ../build.py "$SDK_ROOT" "$NDK_HOME" arm64-v8a --buildtype=release -Db_ndebug=true

BUILT_SO="$WORK_DIR/android/app/src/main/jniLibs/arm64-v8a/libsqueezelite.so"
test -f "$BUILT_SO"

mkdir -p "$OUT_DIR"
cp "$BUILT_SO" "$OUT_SO"

LLVM_BIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
"$LLVM_BIN/llvm-strip" --strip-unneeded "$OUT_SO"

echo "==> Verifiserer eksporterte JNI-symboler, null libssl og 16 KB page-size..."
"$LLVM_BIN/llvm-nm" -D "$OUT_SO" | grep -q "Java_org_lyrion_squeezelite_Library_start"
"$LLVM_BIN/llvm-nm" -D "$OUT_SO" | grep -q "Java_org_lyrion_squeezelite_Library_stop"
"$LLVM_BIN/llvm-nm" -D "$OUT_SO" | grep -q "Java_org_lyrion_squeezelite_Library_stopOutputNow"
if "$LLVM_BIN/llvm-nm" -D "$OUT_SO" | grep -q "SSL_connect"; then
  echo "FEIL: Fant uventet SSL_connect i libsqueezelite.so!"
  exit 1
fi
"$LLVM_BIN/llvm-readelf" -lW "$OUT_SO" | grep "LOAD"
"$LLVM_BIN/llvm-readelf" -lW "$OUT_SO" | grep "LOAD" | grep -q "0x4000"

ls -lh "$OUT_SO"
echo "==> libsqueezelite.so bygget og verifisert OK."
