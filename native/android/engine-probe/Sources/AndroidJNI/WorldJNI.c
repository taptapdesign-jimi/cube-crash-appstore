#include "AndroidJNI.h"
#include <jni.h>
#include <stdlib.h>
#include <string.h>

extern char *sts_android_world_session_layout(const void *, int32_t, int32_t, double, double,
                                               const char *, int32_t, void **);
extern char *sts_android_world_ambient_next(void *, int32_t, double, double, int32_t);
extern void sts_android_world_ambient_release(void *);

JNIEXPORT jbyteArray JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_project(
        JNIEnv *env, jclass type, jbyteArray input, jint world, jdouble width, jdouble height,
        jstring directory, jint returnBoard, jlongArray ambientHandle) {
    (void) type;
    if (input == NULL || ambientHandle == NULL || (*env)->GetArrayLength(env, ambientHandle) != 1) {
        return NULL;
    }

    jsize inputSize = (*env)->GetArrayLength(env, input);
    jbyte *inputBytes = (*env)->GetByteArrayElements(env, input, NULL);
    if (inputBytes == NULL) {
        return NULL;
    }
    const char *path = directory == NULL ? NULL : (*env)->GetStringUTFChars(env, directory, NULL);
    if (directory != NULL && path == NULL) {
        (*env)->ReleaseByteArrayElements(env, input, inputBytes, JNI_ABORT);
        return NULL;
    }
    void *session = NULL;
    char *projected = sts_android_world_session_layout(inputBytes, inputSize, world, width, height, path, returnBoard, &session);
    if (path != NULL) (*env)->ReleaseStringUTFChars(env, directory, path);
    (*env)->ReleaseByteArrayElements(env, input, inputBytes, JNI_ABORT);
    if (projected == NULL) {
        return NULL;
    }

    jsize outputSize = (jsize) strlen(projected);
    jbyteArray output = (*env)->NewByteArray(env, outputSize);
    if (output != NULL) {
        (*env)->SetByteArrayRegion(env, output, 0, outputSize, (const jbyte *) projected);
        if (!(*env)->ExceptionCheck(env)) {
            jlong handle = (jlong)(intptr_t)session;
            (*env)->SetLongArrayRegion(env, ambientHandle, 0, 1, &handle);
        }
    }
    free(projected);
    if (output == NULL || (*env)->ExceptionCheck(env)) {
        sts_android_world_ambient_release(session);
        return NULL;
    }
    return output;
}

JNIEXPORT jbyteArray JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_nextAmbient(JNIEnv *env, jclass type,
        jlong handle, jint world, jdouble top, jdouble bottom, jint mask) {
    (void) type;
    char *plans = sts_android_world_ambient_next((void *)(intptr_t)handle, world, top, bottom, mask);
    if (plans == NULL) return NULL;
    jsize size = (jsize)strlen(plans);
    jbyteArray result = (*env)->NewByteArray(env, size);
    if (result != NULL) (*env)->SetByteArrayRegion(env, result, 0, size, (const jbyte *)plans);
    free(plans);
    return result;
}

JNIEXPORT void JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_releaseAmbient(JNIEnv *env, jclass type, jlong handle) {
    (void) env; (void) type;
    sts_android_world_ambient_release((void *)(intptr_t)handle);
}

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_completedCounts(JNIEnv *env, jclass type, jstring directory) {
    (void) type;
    const char *path = directory == NULL ? NULL : (*env)->GetStringUTFChars(env, directory, NULL);
    if (directory != NULL && path == NULL) return NULL;
    char *json = sts_android_journey_count(path);
    if (path != NULL) (*env)->ReleaseStringUTFChars(env, directory, path);
    if (json == NULL) return NULL;
    jstring result = (*env)->NewStringUTF(env, json);
    free(json);
    return result;
}

extern int32_t sts_android_tutorial_farewell(const char *directory, int32_t acknowledge);

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_tutorialFarewell(JNIEnv *env, jclass type,
        jstring directory, jboolean acknowledge) {
    (void) type;
    if (directory == NULL) return JNI_FALSE;
    const char *path = (*env)->GetStringUTFChars(env, directory, NULL);
    if (path == NULL) return JNI_FALSE;
    int32_t result = sts_android_tutorial_farewell(path, acknowledge ? 1 : 0);
    (*env)->ReleaseStringUTFChars(env, directory, path);
    return result ? JNI_TRUE : JNI_FALSE;
}

extern char *sts_android_journey_backpack(const char *directory, int32_t world);
extern int32_t sts_android_journey_backpack_read(const char *directory, const char *ids_json);

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_journeyBackpack(JNIEnv *env, jclass type,
        jstring saveDirectory, jint world) {
    (void) type;
    if (saveDirectory == NULL) return NULL;
    const char *directory = (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (directory == NULL) return NULL;
    char *snapshot = sts_android_journey_backpack(directory, world);
    (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    if (snapshot == NULL) return NULL;
    jstring result = (*env)->NewStringUTF(env, snapshot);
    free(snapshot);
    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_markJourneyBackpackRead(JNIEnv *env, jclass type,
        jstring saveDirectory, jstring idsJSON) {
    (void) type;
    if (saveDirectory == NULL || idsJSON == NULL) return JNI_FALSE;
    const char *directory = (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (directory == NULL) return JNI_FALSE;
    const char *json = (*env)->GetStringUTFChars(env, idsJSON, NULL);
    jboolean result = json != NULL && sts_android_journey_backpack_read(directory, json) != 0;
    if (json != NULL) (*env)->ReleaseStringUTFChars(env, idsJSON, json);
    (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    return result;
}

extern char *sts_android_arcade_box(const char *directory);

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_arcadeBox(JNIEnv *env, jclass type, jstring saveDirectory) {
    (void) type;
    if (saveDirectory == NULL) return NULL;
    const char *directory = (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (directory == NULL) return NULL;
    char *snapshot = sts_android_arcade_box(directory);
    (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    if (snapshot == NULL) return NULL;
    jstring result = (*env)->NewStringUTF(env, snapshot);
    free(snapshot);
    return result;
}

extern void *sts_arcade_stage_create(int32_t columns, uint64_t seed, int32_t variant,
        const char *directory, int32_t restarting, int32_t tablet);
extern char *sts_android_arcade_card(int32_t variant, const char *directory);

JNIEXPORT jlong JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_arcadeStage(JNIEnv *env, jclass type,
        jint columns, jlong seed, jint variant, jstring saveDirectory, jboolean restarting, jboolean tablet) {
    (void) type;
    if (saveDirectory == NULL) return 0;
    const char *directory = (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (directory == NULL) return 0;
    void *stage = sts_arcade_stage_create(columns, (uint64_t)seed, variant, directory,
                                        restarting ? 1 : 0, tablet ? 1 : 0);
    (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    return (jlong)(intptr_t)stage;
}

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_arcadeCard(JNIEnv *env, jclass type,
        jint variant, jstring saveDirectory) {
    (void) type;
    if (saveDirectory == NULL) return NULL;
    const char *directory = (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (directory == NULL) return NULL;
    char *snapshot = sts_android_arcade_card(variant, directory);
    (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    if (snapshot == NULL) return NULL;
    jstring result = (*env)->NewStringUTF(env, snapshot);
    free(snapshot);
    return result;
}

extern void *sts_journey_stage_create(int32_t columns, uint64_t seed, int32_t fixture,
        int32_t board, const char *directory, int32_t restarting, int32_t tablet);
extern char *sts_stage_project(void *stage, int32_t action);
extern int32_t sts_stage_expire_combo(void *stage, double now);
extern int32_t sts_stage_backpack_read(void *stage, const char *id);
extern void sts_stage_release(void *stage);

JNIEXPORT jlong JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_open(JNIEnv *env, jclass type, jint columns, jlong seed,
        jint fixture, jint board, jstring saveDirectory, jboolean restarting, jboolean tablet) {
    const char *directory = saveDirectory == NULL ? NULL : (*env)->GetStringUTFChars(env, saveDirectory, NULL);
    if (saveDirectory != NULL && directory == NULL) return 0;
    void *stage = sts_journey_stage_create(columns, (uint64_t)seed, fixture, board, directory, restarting ? 1 : 0, tablet ? 1 : 0);
    if (directory != NULL) (*env)->ReleaseStringUTFChars(env, saveDirectory, directory);
    return (jlong)(intptr_t)stage;
}

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_project(JNIEnv *env, jclass type, jlong stage, jint action) {
    char *snapshot = sts_stage_project((void *)(intptr_t)stage, action);
    if (!snapshot) return NULL;
    // The projected Stage 1 state uses only ASCII field names, IDs and values.
    jstring result = (*env)->NewStringUTF(env, snapshot);
    free(snapshot);
    return result;
}

extern int32_t sts_stage_hud_coin_arrived(void *stage, const char *receipt_id);
extern char *sts_stage_laser_layout(void *stage, double width, double height, double left, double top, double pitch);

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_laserLayout(JNIEnv *env, jclass type, jlong stage,
        jdouble width, jdouble height, jdouble left, jdouble top, jdouble pitch) {
    (void) type;
    char *result = sts_stage_laser_layout((void *)(intptr_t)stage, width, height, left, top, pitch);
    if (!result) return NULL;
    jstring value = (*env)->NewStringUTF(env, result);
    free(result);
    return value;
}

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_expireCombo(JNIEnv *env, jclass type, jlong stage, jdouble now) {
    (void) env; (void) type;
    return sts_stage_expire_combo((void *)(intptr_t)stage, now) != 0;
}

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_readBackpackDie(JNIEnv *env, jclass type, jlong stage, jstring itemID) {
    (void) type;
    if (itemID == NULL) return JNI_FALSE;
    const char *id = (*env)->GetStringUTFChars(env, itemID, NULL);
    if (id == NULL) return JNI_FALSE;
    jboolean read = sts_stage_backpack_read((void *)(intptr_t)stage, id) != 0;
    (*env)->ReleaseStringUTFChars(env, itemID, id);
    return read;
}

JNIEXPORT jint JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_coinArrived(JNIEnv *env, jclass type, jlong stage, jstring receiptID) {
    (void) type;
    if (receiptID == NULL) return -1;
    const char *id = (*env)->GetStringUTFChars(env, receiptID, NULL);
    if (id == NULL) return -1;
    jint score = sts_stage_hud_coin_arrived((void *)(intptr_t)stage, id);
    (*env)->ReleaseStringUTFChars(env, receiptID, id);
    return score;
}

JNIEXPORT void JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_release(JNIEnv *env, jclass type, jlong stage) {
    sts_stage_release((void *)(intptr_t)stage);
}

extern int32_t sts_stage_entry_frame(void *stage, double seconds, float *buffer, int32_t count);

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_sampleEntry(JNIEnv *env, jclass type, jlong stage,
        jdouble seconds, jfloatArray buffer) {
    if (!buffer) return JNI_FALSE;
    jsize count = (*env)->GetArrayLength(env, buffer);
    jfloat *values = (*env)->GetFloatArrayElements(env, buffer, NULL);
    if (!values) return JNI_FALSE;
    int32_t accepted = sts_stage_entry_frame((void *)(intptr_t)stage, seconds, values, count);
    (*env)->ReleaseFloatArrayElements(env, buffer, values, accepted ? 0 : JNI_ABORT);
    return accepted ? JNI_TRUE : JNI_FALSE;
}

extern int32_t sts_stage_gesture(void *stage, int32_t action, int32_t column, int32_t row,
                                 int32_t finger, double now);

JNIEXPORT jboolean JNICALL
Java_com_taptapdesign_stacktosix_ForestStageView_gesture(JNIEnv *env, jclass type, jlong stage,
        jint action, jint column, jint row, jint finger, jdouble now) {
    return sts_stage_gesture((void *)(intptr_t)stage, action, column, row, finger, now) != 0;
}

extern char *sts_journey_transition_frames(double width, double height, double glyphWidth, uint64_t seed,
                                           int32_t board, int32_t variation);

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_JourneyStageTransitionView_buildFrames(JNIEnv *env, jclass type,
        jdouble width, jdouble height, jdouble glyphWidth, jlong seed, jint board, jint variation) {
    (void) type;
    char *projection = sts_journey_transition_frames(width, height, glyphWidth, (uint64_t)seed, board, variation);
    if (!projection) return NULL;
    jstring result = (*env)->NewStringUTF(env, projection);
    free(projection);
    return result;
}

extern char *sts_android_developer_command(const char *directory, const char *request);

JNIEXPORT jstring JNICALL
Java_com_taptapdesign_stacktosix_NativeWorldLayout_developerCommand(JNIEnv *env, jclass type,
        jstring directoryValue, jstring requestValue) {
    (void) type;
    if (directoryValue == NULL || requestValue == NULL) return NULL;
    const char *directory = (*env)->GetStringUTFChars(env, directoryValue, NULL);
    if (directory == NULL) return NULL;
    const char *request = (*env)->GetStringUTFChars(env, requestValue, NULL);
    char *reply = request == NULL ? NULL : sts_android_developer_command(directory, request);
    if (request != NULL) (*env)->ReleaseStringUTFChars(env, requestValue, request);
    (*env)->ReleaseStringUTFChars(env, directoryValue, directory);
    if (reply == NULL) return NULL;
    jstring result = (*env)->NewStringUTF(env, reply);
    free(reply);
    return result;
}
