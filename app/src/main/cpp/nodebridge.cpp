// สะพาน JNI: เรียก node::Start() ของ nodejs-mobile (เรียกได้ครั้งเดียวต่อโปรเซส)
#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <unistd.h>
#include <cstdlib>
#include <cstring>
#include <cstdio>

namespace node {
int Start(int argc, char* argv[]);
}

static int g_pipe[2];

// อ่าน stdout/stderr ของ Node แล้วส่งเข้า logcat (tag: TikNode)
static void* logLoop(void*) {
    char buf[2048];
    ssize_t n;
    while ((n = read(g_pipe[0], buf, sizeof(buf) - 1)) > 0) {
        if (buf[n - 1] == '\n') n--;
        buf[n] = '\0';
        __android_log_write(ANDROID_LOG_INFO, "TikNode", buf);
    }
    return nullptr;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_chang_tiklive_NodeBridge_startNode(JNIEnv* env, jobject /*thiz*/, jobjectArray arguments) {
    setvbuf(stdout, nullptr, _IONBF, 0);
    setvbuf(stderr, nullptr, _IONBF, 0);
    if (pipe(g_pipe) == 0) {
        dup2(g_pipe[1], STDOUT_FILENO);
        dup2(g_pipe[1], STDERR_FILENO);
        pthread_t t;
        if (pthread_create(&t, nullptr, logLoop, nullptr) == 0) pthread_detach(t);
    }

    jsize argc = env->GetArrayLength(arguments);
    size_t total = 0;
    for (jsize i = 0; i < argc; i++) {
        jstring s = (jstring) env->GetObjectArrayElement(arguments, i);
        const char* c = env->GetStringUTFChars(s, nullptr);
        total += strlen(c) + 1;
        env->ReleaseStringUTFChars(s, c);
        env->DeleteLocalRef(s);
    }

    // libuv ต้องการ argv ที่อยู่ติดกันในหน่วยความจำก้อนเดียว
    char* buffer = (char*) calloc(total, sizeof(char));
    char** argv = (char**) calloc(argc + 1, sizeof(char*));
    char* cur = buffer;
    for (jsize i = 0; i < argc; i++) {
        jstring s = (jstring) env->GetObjectArrayElement(arguments, i);
        const char* c = env->GetStringUTFChars(s, nullptr);
        size_t len = strlen(c);
        memcpy(cur, c, len + 1);
        argv[i] = cur;
        cur += len + 1;
        env->ReleaseStringUTFChars(s, c);
        env->DeleteLocalRef(s);
    }
    return (jint) node::Start((int) argc, argv);
}
