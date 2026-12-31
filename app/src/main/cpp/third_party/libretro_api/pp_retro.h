/* PocketPlug - how an emulator that comes as a libretro core is reached: each is a shared library whose only visible name
 * is a function that gives this table, so that several can be there at once.
 * SPDX-License-Identifier: MIT */
#ifndef PP_RETRO_H
#define PP_RETRO_H
#include <stdbool.h>
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
struct retro_game_info; struct retro_system_av_info;
/* (the callbacks as plain pointers: each core has its own copy of libretro.h) */
struct PpRetro {
    void (*set_environment)(void*); void (*set_video_refresh)(void*); void (*set_audio_sample)(void*); void (*set_audio_sample_batch)(void*);
    void (*set_input_poll)(void*); void (*set_input_state)(void*);
    void (*init)(void); void (*deinit)(void);
    void (*get_system_av_info)(struct retro_system_av_info*);
    void (*set_controller_port_device)(unsigned, unsigned);
    void (*reset)(void); void (*run)(void);
    size_t (*serialize_size)(void); bool (*serialize)(void*, size_t); bool (*unserialize)(const void*, size_t);
    bool (*load_game)(const struct retro_game_info*); void (*unload_game)(void);
    void* (*get_memory_data)(unsigned); size_t (*get_memory_size)(unsigned);
};
#ifdef __cplusplus
}
#endif
#define PP_RETRO_API(name) \
    __attribute__((visibility("default"))) const struct PpRetro* name(void) { \
        static const struct PpRetro t = { (void (*)(void*))retro_set_environment, (void (*)(void*))retro_set_video_refresh, (void (*)(void*))retro_set_audio_sample, \
            (void (*)(void*))retro_set_audio_sample_batch, (void (*)(void*))retro_set_input_poll, (void (*)(void*))retro_set_input_state, retro_init, retro_deinit, \
            retro_get_system_av_info, retro_set_controller_port_device, retro_reset, retro_run, retro_serialize_size, retro_serialize, retro_unserialize, \
            retro_load_game, retro_unload_game, retro_get_memory_data, retro_get_memory_size }; \
        return &t; }
#endif
