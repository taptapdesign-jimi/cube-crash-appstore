#ifndef STACK_TO_SIX_ANDROID_JNI_H
#define STACK_TO_SIX_ANDROID_JNI_H

#include <stdint.h>

char *sts_android_world_layout(const void *bytes, int32_t count, int32_t world, double width, double height);

char *sts_android_saved_world_layout(const void *bytes, int32_t count, int32_t world, double width, double height,
                                     const char *directory, int32_t return_board);
char *sts_android_journey_count(const char *directory);

#endif
