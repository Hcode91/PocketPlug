/* PocketPlug: starts DtCyber in PlatoHostService's own process.
   SPDX-License-Identifier: GPL-3.0-only */
#include "host.h"
#include <jni.h>

JNIEXPORT void JNICALL Java_com_hcode91_pocketplug_PlatoHostService_hostRun(JNIEnv *env, jobject self, jstring dir, jint port)
    {
    (void)self;
    const char *d = (*env)->GetStringUTFChars(env, dir, NULL);
    hostRun(d, port);
    (*env)->ReleaseStringUTFChars(env, dir, d);
    }

JNIEXPORT void JNICALL Java_com_hcode91_pocketplug_PlatoHostService_hostStop(JNIEnv *env, jobject self) { (void)env; (void)self; hostStop(); }
