// SPDX-License-Identifier: GPL-3.0-or-later
// The other half of test/Native.java.
#include <jni.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <mutex>
#include <condition_variable>
#include <stdexcept>
#include <string>
#include <thread>
#include <vector>

#define J(type, name, ...) extern "C" JNIEXPORT type JNICALL Java_test_Native_##name(JNIEnv *env, ##__VA_ARGS__)

static JavaVM *machine;
static jclass self;

// Runs before anything else.
static struct Before {
    std::string text;
    Before() : text("before") {}
} before;

static jint registered(JNIEnv *, jclass, jlong a, jint b) { return (jint)(a >> 32) + b; }

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *) {
    machine = vm;
    JNIEnv *env;
    if (vm->GetEnv((void **)&env, JNI_VERSION_1_6) != JNI_OK) return -1;
    self = (jclass)env->NewGlobalRef(env->FindClass("test/Native"));
    JNINativeMethod all[] = {{(char *)"registered", (char *)"(JI)I", (void *)registered}};
    return env->RegisterNatives(self, all, 1) == 0 ? JNI_VERSION_1_6 : -1;
}

// The JDK and Android do not agree about what this takes.
static void attach(JNIEnv **env) {
#ifdef __ANDROID__
    machine->AttachCurrentThread(env, nullptr);
#else
    machine->AttachCurrentThread((void **)env, nullptr);
#endif
}

static jstring text(JNIEnv *env, const std::string &from) { return env->NewStringUTF(from.c_str()); }

static std::string text(JNIEnv *env, jstring from) {
    if (!from) return "null";
    const char *chars = env->GetStringUTFChars(from, nullptr);
    std::string out = chars;
    env->ReleaseStringUTFChars(from, chars);
    return out;
}

J(jint, add, jclass, jint a, jint b) { return a + b; }

J(jdouble, mix, jclass, jbyte a, jshort b, jchar c, jint d, jlong e, jfloat f, jdouble g, jboolean h, jlong i, jint j,
  jfloat k, jdouble l, jdouble m, jfloat n, jfloat o, jdouble p, jdouble q, jfloat r, jdouble s) {
    return a + b * 2 + c * 3 + d * 4 + e * 5 + f * 6 + g * 7 + h * 8 + i * 9 + j * 10 + k * 11 + l * 12 + m * 13 +
           n * 14 + o * 15 + p * 16 + q * 17 + r * 18 + s * 19;
}

J(jstring, members, jobject me) {
    jclass c = env->GetObjectClass(me);
    jfieldID count = env->GetFieldID(c, "count", "I"), name = env->GetFieldID(c, "name", "Ljava/lang/String;");
    jfieldID total = env->GetStaticFieldID(c, "total", "J"), half = env->GetStaticFieldID(c, "half", "D");
    std::string out = text(env, (jstring)env->GetObjectField(me, name)) + std::to_string(env->GetIntField(me, count)) +
                      " " + std::to_string(env->GetStaticLongField(c, total)) + " " +
                      std::to_string(env->GetStaticDoubleField(c, half));
    env->SetIntField(me, count, 12);
    env->SetObjectField(me, name, text(env, "second"));
    env->SetStaticLongField(c, total, -5);
    env->SetStaticDoubleField(c, half, 0.125);
    return text(env, out);
}

J(jstring, calls, jobject me, jobject on) {
    const char *shape = "(Ljava/lang/String;IJFDZCBS)Ljava/lang/String;";
    jmethodID greet = env->GetMethodID(self, "greet", shape);
    jstring who = text(env, "you");
    std::string out;
    out += text(env, (jstring)env->CallObjectMethod(on, greet, who, 3, (jlong)1 << 35, 1.5f, 2.25, JNI_TRUE, 'x', -7, -300));
    jvalue values[9];
    values[0].l = who, values[1].i = -1, values[2].j = -2, values[3].f = 0.5f, values[4].d = -4;
    values[5].z = 0, values[6].c = 'y', values[7].b = 8, values[8].s = 9;
    out += ", " + text(env, (jstring)env->CallNonvirtualObjectMethodA(on, self, greet, values));
    out += ", " + std::to_string(env->CallStaticIntMethod(self, env->GetStaticMethodID(self, "twice", "(I)I"), 21));
    out += ", " + std::to_string(env->CallStaticFloatMethod(self, env->GetStaticMethodID(self, "third", "(F)F"), 1.5f));
    jobject made = env->NewObject(self, env->GetMethodID(self, "<init>", "(ILjava/lang/String;D)V"), 99, who, 0.75);
    jmethodID say = env->GetMethodID(self, "show", "()Ljava/lang/String;");
    out += ", " + text(env, (jstring)env->CallObjectMethod(made, say));
    jobject empty = env->AllocObject(self);
    out += ", " + text(env, (jstring)env->CallObjectMethod(empty, say));
    return text(env, out);
}

J(jlong, down, jobject me, jint depth) {
    return env->CallLongMethod(me, env->GetMethodID(self, "deeper", "(I)J"), depth);
}

J(jstring, letters, jclass, jstring from) {
    std::string out = std::to_string(env->GetStringLength(from)) + " " + std::to_string(env->GetStringUTFLength(from));
    const jchar *units = env->GetStringChars(from, nullptr);
    for (jsize i = 0; i < env->GetStringLength(from); i++) out += " " + std::to_string(units[i]);
    std::vector<jchar> back(units, units + env->GetStringLength(from));
    env->ReleaseStringChars(from, units);
    const char *bytes = env->GetStringUTFChars(from, nullptr);
    for (const char *b = bytes; *b; b++) out += "," + std::to_string((unsigned char)*b);
    jstring again = env->NewStringUTF(bytes);
    env->ReleaseStringUTFChars(from, bytes);
    std::reverse(back.begin(), back.end());
    jstring turned = env->NewString(back.data(), (jsize)back.size());
    jmethodID same = env->GetMethodID(env->FindClass("java/lang/String"), "equals", "(Ljava/lang/Object;)Z");
    out += env->CallBooleanMethod(from, same, again) ? " same" : " other";
    out += env->CallBooleanMethod(from, same, turned) ? " same" : " other";
    return text(env, out);
}

J(jstring, cut, jclass, jstring from, jint start, jint count) {
    char bytes[64] = {};
    jchar units[16] = {};
    env->GetStringUTFRegion(from, start, count, bytes);
    if (env->ExceptionCheck()) return nullptr;
    env->GetStringRegion(from, start, count, units);
    return text(env, std::string(bytes) + (char)units[0]);
}

J(jintArray, sorted, jclass, jintArray values) {
    jsize size = env->GetArrayLength(values);
    jint *all = env->GetIntArrayElements(values, nullptr);
    std::sort(all, all + size);
    jintArray out = env->NewIntArray(size);
    env->SetIntArrayRegion(out, 0, size, all);
    env->ReleaseIntArrayElements(values, all, 0);
    return out;
}

J(jdouble, sum, jclass, jdoubleArray a, jfloatArray b, jbooleanArray c) {
    double out = 0;
    double *first = (double *)env->GetPrimitiveArrayCritical(a, nullptr);
    for (int i = 0; i < 2; i++) out += first[i];
    env->ReleasePrimitiveArrayCritical(a, first, JNI_ABORT);
    jfloat second[2];
    env->GetFloatArrayRegion(b, 0, 2, second);
    jboolean *third = env->GetBooleanArrayElements(c, nullptr);
    for (int i = 0; i < 2; i++) out += third[i] ? second[i] : 100;
    env->ReleaseBooleanArrayElements(c, third, 0);
    return out;
}

J(jstring, region, jclass, jbyteArray values, jint from, jint count) {
    jbyte some[8];
    env->GetByteArrayRegion(values, from, count, some);
    if (jthrowable error = env->ExceptionOccurred()) {
        env->ExceptionClear();
        bool right = env->IsInstanceOf(error, env->FindClass("java/lang/ArrayIndexOutOfBoundsException"));
        return text(env, right ? "outside" : "something else");
    }
    std::string out;
    for (int i = 0; i < count; i++) out += std::to_string(some[i]) + ";";
    return text(env, out);
}

J(jobjectArray, words, jclass, jobjectArray parts) {
    jsize size = env->GetArrayLength(parts);
    jobjectArray out = env->NewObjectArray(size + 1, env->FindClass("java/lang/Object"), text(env, "last"));
    for (jsize i = 0; i < size; i++) env->SetObjectArrayElement(out, i, env->GetObjectArrayElement(parts, size - 1 - i));
    return out;
}

J(jstring, throwing, jclass, jint how) {
    jmethodID fails = env->GetStaticMethodID(self, "fails", "(Ljava/lang/String;)Ljava/lang/Object;");
    switch (how) {
        case 0: env->ThrowNew(env->FindClass("java/io/IOException"), "from C"); return nullptr;
        case 1: env->CallStaticObjectMethod(self, fails, text(env, "from Java")); return nullptr;
        case 2: {
            env->CallStaticObjectMethod(self, fails, text(env, "kept"));
            jthrowable error = env->ExceptionOccurred();
            env->ExceptionClear();
            jmethodID why = env->GetMethodID(env->GetObjectClass(error), "getMessage", "()Ljava/lang/String;");
            return (jstring)env->CallObjectMethod(error, why);
        }
        case 3: env->GetMethodID(self, "nothing", "()V"); return nullptr;
        case 4: env->GetStaticFieldID(self, "count", "I"); return nullptr;
        default:
            env->FindClass("no/such/Thing");
            bool thrown = env->ExceptionCheck();
            env->ExceptionClear();
            return text(env, thrown ? "no such thing" : "found");
    }
}

J(jstring, kinds, jclass, jobject what) {
    if (!what) return text(env, "[null]");
    std::string out = "[";
    for (const char *name : {"java/lang/CharSequence", "java/lang/Number", "[I", "java/util/List"})
        out += env->IsInstanceOf(what, env->FindClass(name)) ? "1" : "0";
    jclass number = env->FindClass("java/lang/Integer"), above = env->GetSuperclass(number);
    out += env->IsAssignableFrom(number, above) && !env->IsAssignableFrom(above, number) ? "+" : "-";
    return text(env, out + (env->IsSameObject(what, what) ? "]" : "?"));
}

J(jobject, shared, jclass, jint size) { return env->NewDirectByteBuffer(calloc(1, size), size); }

J(jint, seen, jclass, jobject buffer) {
    auto *at = (unsigned char *)env->GetDirectBufferAddress(buffer);
    if (!at) return (jint)env->GetDirectBufferCapacity(buffer);
    at[7] = 99;
    int first;
    memcpy(&first, at, 4);
    return first + (jint)env->GetDirectBufferCapacity(buffer) * 1000;
}

J(jstring, texts, jclass, jint number, jdouble real, jstring from) {
    char out[200];
    snprintf(out, sizeof out, "%d|%05d|%.3f|%s|%zu|%c|%lld|%x", number, number, real, text(env, from).c_str(), sizeof out,
             'q', 1LL << 40, 255);
    double back = 0;
    int whole = 0;
    sscanf("17 2.5", "%d %lf", &whole, &back);
    return text(env, std::string(out) + "|" + std::to_string(whole * back + std::sqrt(16.0) + std::pow(2, 10)));
}

J(jstring, caught, jclass, jint value) {
    try {
        if (value < 0) throw std::out_of_range("below zero");
        return text(env, std::vector<std::string>{"a", "b", "c", "d"}.at((size_t)value));
    } catch (const std::exception &error) {
        return text(env, std::string("caught ") + error.what());
    }
}

J(jlong, threads, jclass, jint count, jobject each) {
    jobject kept = env->NewGlobalRef(each);
    jmethodID run = env->GetMethodID(env->FindClass("java/lang/Runnable"), "run", "()V");
    std::mutex lock;
    std::condition_variable news;
    int ready = 0;
    std::atomic<long> sum{0};
    std::vector<std::thread> all;
    for (int i = 0; i < count; i++)
        all.emplace_back([&, i] {
            JNIEnv *own;
            bool before = machine->GetEnv((void **)&own, JNI_VERSION_1_6) == JNI_EDETACHED;
            attach(&own);
            own->CallVoidMethod(kept, run);
            machine->DetachCurrentThread();
            sum += before ? i : 1000;
            std::unique_lock<std::mutex> held(lock);
            ready++;
            news.notify_all();
        });
    {
        std::unique_lock<std::mutex> held(lock);
        news.wait(held, [&] { return ready == count; });
    }
    for (auto &one : all) one.join();
    env->DeleteGlobalRef(kept);
    return sum;
}

J(jstring, keep, jclass, jobject what) {
    static jobject kept;
    static jweak weak;
    if (what) {
        kept = env->NewGlobalRef(what);
        weak = env->NewWeakGlobalRef(what);
        return text(env, "now");
    }
    jmethodID say = env->GetMethodID(env->FindClass("java/lang/Object"), "toString", "()Ljava/lang/String;");
    jobject local = env->NewLocalRef(weak);
    std::string out = text(env, (jstring)env->CallObjectMethod(kept, say));
    out += env->IsSameObject(local, kept) ? " same" : " gone";
    out += " " + std::to_string(env->GetObjectRefType(local)) + std::to_string(env->GetObjectRefType(kept)) +
           std::to_string(env->GetObjectRefType(weak));
    env->DeleteWeakGlobalRef(weak);
    env->DeleteGlobalRef(kept);
    return text(env, out);
}

J(jint, overloaded__I, jclass, jint) { return 1; }
J(jint, overloaded__Ljava_lang_String_2, jclass, jstring from) { return env->GetStringLength(from); }

J(jint, locked, jobject me) {
    // It is held already, and may be entered once more.
    jint out = env->MonitorEnter(me) == 0 ? 1 : 0;
    out += env->MonitorExit(me) == 0 ? 2 : 0;
    return out;
}

J(jint, perThread, jclass) {
    static thread_local int count = 0;
    static thread_local std::string text = "x";
    text += "y";
    return ++count * 10 + (int)text.size();
}

J(jstring, refs, jclass, jobjectArray many) {
    jsize size = env->GetArrayLength(many), good = 0;
    for (int round = 0; round < 20; round++) {
        env->PushLocalFrame(16);
        for (jsize i = 0; i < size; i += 10) {
            jobject one = env->GetObjectArrayElement(many, i);
            good += one != nullptr;
            env->DeleteLocalRef(one);
        }
        env->PopLocalFrame(nullptr);
    }
    return text(env, std::to_string(good));
}

J(jstring, library, jclass) { return text(env, before.text); }

#include <dirent.h>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

J(jstring, files, jclass, jstring folder) {
    std::string at = text(env, folder), out;
    auto say = [&](const auto &what) {
        if constexpr (std::is_arithmetic_v<std::decay_t<decltype(what)>>) out += std::to_string(what) + " ";
        else out += std::string(what) + " ";
    };
    auto is = [&](const std::string &name) {
        struct stat about;
        if (stat((at + name).c_str(), &about)) return std::string(strerror(errno));
        return S_ISDIR(about.st_mode) ? std::string("folder") : std::to_string(about.st_size);
    };
    say(is("/a")), say(mkdir((at + "/a").c_str(), 0700)), say(mkdir((at + "/a").c_str(), 0700)), say(is("/a"));
    FILE *file = fopen((at + "/a/one").c_str(), "w");
    fprintf(file, "line %d\nline %s\n", 1, "two");
    say(ftell(file)), fclose(file), say(is("/a/one"));
    file = fopen((at + "/a/one").c_str(), "a+");
    fputs("three", file), fseek(file, 5, SEEK_SET);
    char line[100];
    while (fgets(line, sizeof line, file)) line[strcspn(line, "\n")] = 0, say(line);
    say(feof(file)), fclose(file);
    // Two openings of one file, each with a place of its own.
    int a = open((at + "/a/one").c_str(), O_RDWR), b = open((at + "/a/one").c_str(), O_RDONLY);
    char some[8] = {};
    say(read(a, some, 4)), say(some), say(lseek(b, -5, SEEK_END)), say(read(b, some, 7)), say(some), say(write(a, "!", 1));
    lseek(b, 0, SEEK_SET), say(read(b, some, 7)), say(some), say(write(b, "?", 1)), say(strerror(errno));
    void *mapped = mmap(nullptr, 4096, PROT_READ | PROT_WRITE, MAP_SHARED, a, 0);
    memcpy(mapped, "LINE", 4), munmap(mapped, 4096);
    ftruncate(a, 9), fsync(a), close(a), close(b), say(is("/a/one"));
    say(rename((at + "/a/one").c_str(), (at + "/a/two").c_str())), say(is("/a/one")), say(is("/a/two"));
    say(rmdir((at + "/a").c_str()));
    std::vector<std::string> names;
    DIR *all = opendir(at.c_str());
    while (dirent *one = readdir(all)) names.push_back(one->d_name);
    closedir(all), std::sort(names.begin(), names.end());
    for (auto &name : names) say(name);
    say(open((at + "/a/none").c_str(), O_RDONLY)), say(open((at + "/a/two").c_str(), O_CREAT | O_EXCL | O_RDWR, 0600));
    char made[200];
    snprintf(made, sizeof made, "%s/madeXXXXXX", at.c_str());
    int c = mkstemp(made);
    say(c > 2), say(pwrite(c, "xyz", 3, 2)), close(c);
    std::thread([&] { say(is(made + at.size())), say(unlink(made)), say(is(made + at.size())); }).join();
    unsigned chance = 0;
    int d = open("/dev/urandom", O_RDONLY);
    say(read(d, &chance, sizeof chance)), close(d);
    return text(env, out + (chance ? "chance" : "nothing"));
}
