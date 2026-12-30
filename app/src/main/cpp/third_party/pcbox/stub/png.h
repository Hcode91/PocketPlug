/* PocketPlug: screenshots are the app's business; this only lets video.c compile. */
#pragma once
#include <stdio.h>
typedef void *png_structp, *png_infop; typedef unsigned char png_byte, *png_bytep;
#define PNG_LIBPNG_VER_STRING ""
#define PNG_COLOR_TYPE_RGB 2
#define PNG_INTERLACE_NONE 0
#define PNG_COMPRESSION_TYPE_BASE 0
#define PNG_COMPRESSION_TYPE_DEFAULT 0
#define PNG_FILTER_TYPE_BASE 0
#define PNG_FILTER_TYPE_DEFAULT 0
#define png_create_write_struct(...) NULL
#define png_create_info_struct(p) NULL
#define png_init_io(...) ((void)0)
#define png_set_IHDR(...) ((void)0)
#define png_write_info(...) ((void)0)
#define png_write_image(...) ((void)0)
#define png_write_end(...) ((void)0)
#define png_get_rowbytes(...) 0
#define png_destroy_write_struct(...) ((void)0)
#define png_set_compression_level(...) ((void)0)
