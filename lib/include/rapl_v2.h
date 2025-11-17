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
 * @file rapl_v2.h
 * @brief Modern RAPL interface with auto-detection for Intel 2011-2024 and AMD Zen 2+ CPUs
 * @version 2.0
 * @date 2024-11-17
 */

#ifndef _RAPL_V2_H_
#define _RAPL_V2_H_

#include "cpu_detect.h"

#ifdef __cplusplus
extern "C" {
#endif

/**
 * RAPL Configuration structure
 */
typedef struct {
    int initialized;          /**< Initialization flag */
    cpu_vendor_t cpu_vendor;  /**< CPU vendor */
    cpu_model_t cpu_model;    /**< CPU model */
    double power_units;       /**< Power units (Watts) */
    double energy_units;      /**< Energy units (Joules) */
    double time_units;        /**< Time units (Seconds) */
    int has_pkg;              /**< Package domain available */
    int has_pp0;              /**< PP0 (Core) domain available */
    int has_pp1;              /**< PP1 (Graphics) domain available */
    int has_dram;             /**< DRAM domain available */
    int has_psys;             /**< PSYS (Platform) domain available */
} rapl_config_t;

/**
 * Initialize RAPL v2 interface
 *
 * This function:
 * - Detects CPU vendor and model
 * - Verifies RAPL support
 * - Reads RAPL power/energy/time units
 * - Detects available RAPL domains
 *
 * @return 0 on success, -1 on error
 */
int rapl_v2_init(void);

/**
 * Get RAPL configuration
 *
 * @return Pointer to RAPL configuration (read-only)
 */
const rapl_config_t* rapl_v2_get_config(void);

/**
 * Read package energy counter
 *
 * @param cpu CPU number to read from
 * @param energy Output: Energy in Joules
 * @return 0 on success, -1 on error
 */
int rapl_v2_read_pkg_energy(int cpu, double *energy);

/**
 * Read PP0 (Core) energy counter
 *
 * @param cpu CPU number to read from
 * @param energy Output: Energy in Joules
 * @return 0 on success, -1 on error
 */
int rapl_v2_read_pp0_energy(int cpu, double *energy);

/**
 * Read PP1 (Graphics) energy counter
 *
 * @param cpu CPU number to read from
 * @param energy Output: Energy in Joules
 * @return 0 on success, -1 on error
 */
int rapl_v2_read_pp1_energy(int cpu, double *energy);

/**
 * Read DRAM energy counter
 *
 * @param cpu CPU number to read from
 * @param energy Output: Energy in Joules
 * @return 0 on success, -1 on error
 */
int rapl_v2_read_dram_energy(int cpu, double *energy);

/**
 * Read PSYS (Platform) energy counter
 *
 * Available on Skylake and later Intel CPUs
 *
 * @param cpu CPU number to read from
 * @param energy Output: Energy in Joules
 * @return 0 on success, -1 on error
 */
int rapl_v2_read_psys_energy(int cpu, double *energy);

/**
 * Set package power limit
 *
 * @param cpu CPU number to configure
 * @param power_limit Power limit in Watts
 * @return 0 on success, -1 on error
 */
int rapl_v2_set_pkg_power_limit(int cpu, double power_limit);

/**
 * Set DRAM power limit
 *
 * @param cpu CPU number to configure
 * @param power_limit Power limit in Watts
 * @return 0 on success, -1 on error
 */
int rapl_v2_set_dram_power_limit(int cpu, double power_limit);

/**
 * Print RAPL configuration to stdout
 */
void rapl_v2_print_config(void);

#ifdef __cplusplus
}
#endif

#endif /* _RAPL_V2_H_ */
