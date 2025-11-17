/*
 * The PomPP software including libraries and tools is developed by the
 * PomPP (Power Management Framework for Post-Petascale Supercomputers)
 * research project supported by the JST, CREST research program.
 * The copyrights for code used under license from other parties are
 * included in the corresponding files.
 *
 * Copyright (c) 2015-2024, The PomPP research team.
 */

/**
 * @file cpu_detect.h
 * @brief CPU detection for modern Intel, AMD, and ARM processors
 * @version 2.0
 * @date 2024-11-17
 */

#ifndef _CPU_DETECT_H_
#define _CPU_DETECT_H_

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * CPU Vendor enumeration
 */
typedef enum {
    CPU_VENDOR_UNKNOWN = 0,
    CPU_VENDOR_INTEL   = 1,
    CPU_VENDOR_AMD     = 2,
    CPU_VENDOR_ARM     = 3
} cpu_vendor_t;

/**
 * CPU Model enumeration
 */
typedef enum {
    CPU_MODEL_UNKNOWN = 0,

    /* Intel CPUs */
    CPU_MODEL_SANDY_BRIDGE    = 100,
    CPU_MODEL_IVY_BRIDGE      = 101,
    CPU_MODEL_HASWELL         = 102,
    CPU_MODEL_BROADWELL       = 103,
    CPU_MODEL_SKYLAKE         = 104,
    CPU_MODEL_CASCADE_LAKE    = 105,
    CPU_MODEL_ICE_LAKE        = 106,
    CPU_MODEL_SAPPHIRE_RAPIDS = 107,
    CPU_MODEL_EMERALD_RAPIDS  = 108,

    /* AMD CPUs */
    CPU_MODEL_AMD_NAPLES      = 200,  /* EPYC Zen */
    CPU_MODEL_AMD_ROME        = 201,  /* EPYC Zen 2 */
    CPU_MODEL_AMD_MILAN       = 202,  /* EPYC Zen 3 */
    CPU_MODEL_AMD_GENOA       = 203,  /* EPYC Zen 4 */

    /* ARM CPUs (for future support) */
    CPU_MODEL_ARM_NEOVERSE_N1 = 300,
    CPU_MODEL_ARM_NEOVERSE_V1 = 301,
    CPU_MODEL_ARM_A64FX       = 302
} cpu_model_t;

/**
 * CPU Information structure
 */
typedef struct {
    cpu_vendor_t vendor;       /**< CPU vendor */
    cpu_model_t  model;        /**< CPU model */
    uint8_t      family;       /**< CPU family */
    uint8_t      model_num;    /**< CPU model number */
    uint8_t      stepping;     /**< CPU stepping */
    int          initialized;  /**< Initialization flag */
} cpu_info_t;

/**
 * Initialize CPU detection
 *
 * @return 0 on success, -1 on error
 */
int cpu_detect_init(void);

/**
 * Get CPU vendor
 *
 * @return CPU vendor enumeration
 */
cpu_vendor_t cpu_get_vendor(void);

/**
 * Get CPU model
 *
 * @return CPU model enumeration
 */
cpu_model_t cpu_get_model(void);

/**
 * Get CPU information structure
 *
 * @return Pointer to CPU info (read-only)
 */
const cpu_info_t* cpu_get_info(void);

/**
 * Check if RAPL is supported on this CPU
 *
 * @return 1 if RAPL is supported, 0 otherwise
 */
int cpu_has_rapl(void);

/**
 * Get CPU model name string
 *
 * @param model CPU model enumeration
 * @return Model name string
 */
const char* cpu_get_model_name(cpu_model_t model);

/**
 * Get CPU vendor name string
 *
 * @param vendor CPU vendor enumeration
 * @return Vendor name string
 */
const char* cpu_get_vendor_name(cpu_vendor_t vendor);

/**
 * Print CPU information to stdout
 */
void cpu_print_info(void);

#ifdef __cplusplus
}
#endif

#endif /* _CPU_DETECT_H_ */
