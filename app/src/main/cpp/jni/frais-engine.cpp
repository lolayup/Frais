#include <jni.h>
#include <string>
#include <vector>
#include "../core/FuzzySearch.hpp"
#include "../core/AppClassifier.hpp"
#include "../core/AppGrouper.hpp"

extern "C" {

JNIEXPORT jintArray JNICALL
Java_com_khaled_frais_app_AppGrouper_nativeGroupAndSort(JNIEnv* env, jobject thiz, jintArray indices, jlongArray usageTimes, jintArray tagIds) {
    if (!indices || !usageTimes || !tagIds) return env->NewIntArray(0);

    jsize len = env->GetArrayLength(indices);
    if (len == 0 || env->GetArrayLength(usageTimes) < len || env->GetArrayLength(tagIds) < len) {
        return env->NewIntArray(0);
    }

    jint* idx_ptr = env->GetIntArrayElements(indices, nullptr);
    jlong* time_ptr = env->GetLongArrayElements(usageTimes, nullptr);
    jint* tag_ptr = env->GetIntArrayElements(tagIds, nullptr);

    if (!idx_ptr || !time_ptr || !tag_ptr) {
        if (idx_ptr) env->ReleaseIntArrayElements(indices, idx_ptr, JNI_ABORT);
        if (time_ptr) env->ReleaseLongArrayElements(usageTimes, time_ptr, JNI_ABORT);
        if (tag_ptr) env->ReleaseIntArrayElements(tagIds, tag_ptr, JNI_ABORT);
        return env->NewIntArray(0);
    }

    std::vector<frais::AppData> apps;
    apps.reserve(len);
    for (jsize i = 0; i < len; i++) {
        apps.push_back({idx_ptr[i], (long)time_ptr[i], tag_ptr[i]});
    }

    env->ReleaseIntArrayElements(indices, idx_ptr, JNI_ABORT);
    env->ReleaseLongArrayElements(usageTimes, time_ptr, JNI_ABORT);
    env->ReleaseIntArrayElements(tagIds, tag_ptr, JNI_ABORT);

    std::vector<frais::GroupData> groups = frais::AppGrouper::groupAndSort(apps);

    // Flatten: [tagId, count, idx1, idx2, ...]
    std::vector<int> flat;
    for (const auto& g : groups) {
        flat.push_back(g.tagId);
        flat.push_back((int)g.appIndices.size());
        for (int idx : g.appIndices) {
            flat.push_back(idx);
        }
    }

    jintArray result = env->NewIntArray(flat.size());
    if (result && !flat.empty()) {
        env->SetIntArrayRegion(result, 0, flat.size(), flat.data());
    }
    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_khaled_frais_utils_FuzzySearch_nativeSearch(JNIEnv* env, jobject thiz, jstring raw, jstring query, jboolean use_fuzzy) {
    if (!raw || !query) return JNI_FALSE;

    const char* raw_str = env->GetStringUTFChars(raw, nullptr);
    const char* query_str = env->GetStringUTFChars(query, nullptr);

    bool result = false;
    if (raw_str && query_str) {
        result = frais::FuzzySearch::search(raw_str, query_str, use_fuzzy);
    }

    if (raw_str) env->ReleaseStringUTFChars(raw, raw_str);
    if (query_str) env->ReleaseStringUTFChars(query, query_str);

    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jintArray JNICALL
Java_com_khaled_frais_app_FilterClassifier_nativeClassify(JNIEnv* env, jobject thiz, jstring package_name, jstring label, jint category) {
    if (!package_name || !label) return env->NewIntArray(0);

    const char* pkg_str = env->GetStringUTFChars(package_name, nullptr);
    const char* lbl_str = env->GetStringUTFChars(label, nullptr);

    std::vector<int> tags;
    if (pkg_str && lbl_str) {
        tags = frais::AppClassifier::classify(pkg_str, lbl_str, category);
    }

    if (pkg_str) env->ReleaseStringUTFChars(package_name, pkg_str);
    if (lbl_str) env->ReleaseStringUTFChars(label, lbl_str);

    jintArray result = env->NewIntArray(tags.size());
    if (result && !tags.empty()) {
        env->SetIntArrayRegion(result, 0, tags.size(), tags.data());
    }

    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_khaled_frais_app_AppInfo_nativeIsGame(JNIEnv* env, jobject thiz, jstring package_name, jint category, jboolean has_game_metadata) {
    if (!package_name) return JNI_FALSE;

    const char* pkg_str = env->GetStringUTFChars(package_name, nullptr);

    bool result = false;
    if (pkg_str) {
        result = frais::AppClassifier::isGame(pkg_str, category, has_game_metadata);
        env->ReleaseStringUTFChars(package_name, pkg_str);
    }

    return result ? JNI_TRUE : JNI_FALSE;
}

}
