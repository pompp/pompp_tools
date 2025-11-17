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
 * @file rapl_v2.c
 * @brief Modern RAPL interface with auto-detection for Intel 2011-2024 and AMD Zen 2+ CPUs
 * @version 2.0
 * @date 2024-11-17
 */

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <math.h>

#include "cpu_detect.h"
#include "rapl_v2.h"
#include "msr.h"

/* RAPL MSR addresses (common across generations) */
#define MSR_RAPL_POWER_UNIT         0x606

/* Package domain (all generations) */
#define MSR_PKG_RAPL_POWER_LIMIT    0x610
#define MSR_PKG_ENERGY_STATUS       0x611
#define MSR_PKG_PERF_STATUS         0x613
#define MSR_PKG_POWER_INFO          0x614

/* PP0 domain (Core) - Intel only */
#define MSR_PP0_POWER_LIMIT         0x638
#define MSR_PP0_ENERGY_STATUS       0x639
#define MSR_PP0_POLICY              0x63A
#define MSR_PP0_PERF_STATUS         0x63B

/* PP1 domain (Graphics) - Client CPUs only */
#define MSR_PP1_POWER_LIMIT         0x640
#define MSR_PP1_ENERGY_STATUS       0x641
#define MSR_PP1_POLICY              0x642

/* DRAM domain - Server CPUs */
#define MSR_DRAM_POWER_LIMIT        0x618
#define MSR_DRAM_ENERGY_STATUS      0x619
#define MSR_DRAM_PERF_STATUS        0x61B
#define MSR_DRAM_POWER_INFO         0x61C

/* PSYS domain (Platform) - Skylake+ */
#define MSR_PLATFORM_ENERGY_COUNTER 0x64D
#define MSR_PLATFORM_POWER_LIMIT    0x65C

/* Global RAPL configuration */
static rapl_config_t g_rapl_config = {
    .initialized = 0,
    .cpu_vendor = CPU_VENDOR_UNKNOWN,
    .cpu_model = CPU_MODEL_UNKNOWN,
    .power_units = 0.0,
    .energy_units = 0.0,
    .time_units = 0.0,
    .has_pkg = 0,
    .has_pp0 = 0,
    .has_pp1 = 0,
    .has_dram = 0,
    .has_psys = 0
};

/**
 * Detect which RAPL domains are available
 */
static void detect_rapl_domains(void)
{
    uint64_t val;
    cpu_model_t model = cpu_get_model();
    cpu_vendor_t vendor = cpu_get_vendor();

    g_rapl_config.cpu_vendor = vendor;
    g_rapl_config.cpu_model = model;

    /* Package domain is always available if RAPL is supported */
    g_rapl_config.has_pkg = 1;

    if (vendor == CPU_VENDOR_INTEL) {
        /* PP0 (Core) domain available on all Intel RAPL CPUs */
        g_rapl_config.has_pp0 = 1;

        /* PP1 (Graphics) domain available on client CPUs */
        /* Not available on server SKUs */
        switch (model) {
            case CPU_MODEL_SANDY_BRIDGE:
            case CPU_MODEL_IVY_BRIDGE:
            case CPU_MODEL_HASWELL:
            case CPU_MODEL_BROADWELL:
            case CPU_MODEL_SKYLAKE:
                /* Client CPUs typically have PP1, but detection via MSR read is safer */
                if (msr_read(0, MSR_PP1_ENERGY_STATUS, &val) == 0) {
                    g_rapl_config.has_pp1 = 1;
                }
                break;
            default:
                g_rapl_config.has_pp1 = 0;
        }

        /* DRAM domain available on server CPUs since Sandy Bridge-EP */
        switch (model) {
            case CPU_MODEL_SANDY_BRIDGE:
            case CPU_MODEL_IVY_BRIDGE:
            case CPU_MODEL_HASWELL:
            case CPU_MODEL_BROADWELL:
            case CPU_MODEL_SKYLAKE:
            case CPU_MODEL_CASCADE_LAKE:
            case CPU_MODEL_ICE_LAKE:
            case CPU_MODEL_SAPPHIRE_RAPIDS:
            case CPU_MODEL_EMERALD_RAPIDS:
                /* Try to read DRAM energy to detect availability */
                if (msr_read(0, MSR_DRAM_ENERGY_STATUS, &val) == 0) {
                    g_rapl_config.has_dram = 1;
                }
                break;
            default:
                g_rapl_config.has_dram = 0;
        }

        /* PSYS (Platform) domain available on Skylake and later */
        switch (model) {
            case CPU_MODEL_SKYLAKE:
            case CPU_MODEL_CASCADE_LAKE:
            case CPU_MODEL_ICE_LAKE:
            case CPU_MODEL_SAPPHIRE_RAPIDS:
            case CPU_MODEL_EMERALD_RAPIDS:
                if (msr_read(0, MSR_PLATFORM_ENERGY_COUNTER, &val) == 0) {
                    g_rapl_config.has_psys = 1;
                }
                break;
            default:
                g_rapl_config.has_psys = 0;
        }

    } else if (vendor == CPU_VENDOR_AMD) {
        /* AMD RAPL (available since Zen 2) */
        /* AMD has Package and Core domains */
        g_rapl_config.has_pp0 = 1;  /* Core domain */
        g_rapl_config.has_pp1 = 0;  /* No graphics domain */
        g_rapl_config.has_psys = 0; /* No platform domain */

        /* AMD has different DRAM support */
        /* Try to detect by attempting to read */
        if (msr_read(0, MSR_DRAM_ENERGY_STATUS, &val) == 0) {
            g_rapl_config.has_dram = 1;
        }
    }
}

/**
 * Read RAPL power units
 */
static int read_rapl_units(void)
{
    uint64_t val;

    if (msr_read(0, MSR_RAPL_POWER_UNIT, &val) != 0) {
        fprintf(stderr, "Error: Failed to read RAPL power units\n");
        return -1;
    }

    /* Power units: bits 0-3 */
    uint32_t power_units = val & 0xF;
    g_rapl_config.power_units = pow(0.5, (double)power_units);

    /* Energy status units: bits 8-12 */
    uint32_t energy_units = (val >> 8) & 0x1F;
    g_rapl_config.energy_units = pow(0.5, (double)energy_units);

    /* Time units: bits 16-19 */
    uint32_t time_units = (val >> 16) & 0xF;
    g_rapl_config.time_units = pow(0.5, (double)time_units);

    return 0;
}

/**
 * Initialize RAPL v2 interface
 */
int rapl_v2_init(void)
{
    if (g_rapl_config.initialized) {
        return 0;  /* Already initialized */
    }

    /* Initialize CPU detection */
    if (cpu_detect_init() != 0) {
        fprintf(stderr, "Error: CPU detection failed\n");
        return -1;
    }

    /* Check if RAPL is supported */
    if (!cpu_has_rapl()) {
        fprintf(stderr, "Error: RAPL not supported on this CPU\n");
        fprintf(stderr, "CPU: %s %s\n",
                cpu_get_vendor_name(cpu_get_vendor()),
                cpu_get_model_name(cpu_get_model()));
        return -1;
    }

    /* Read power units */
    if (read_rapl_units() != 0) {
        return -1;
    }

    /* Detect available RAPL domains */
    detect_rapl_domains();

    g_rapl_config.initialized = 1;

    return 0;
}

/**
 * Get RAPL configuration
 */
const rapl_config_t* rapl_v2_get_config(void)
{
    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }
    return &g_rapl_config;
}

/**
 * Read package energy
 */
int rapl_v2_read_pkg_energy(int cpu, double *energy)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_pkg) {
        return -1;
    }

    if (msr_read(cpu, MSR_PKG_ENERGY_STATUS, &val) != 0) {
        return -1;
    }

    /* Energy value is in bits 0-31 */
    uint32_t raw_energy = val & 0xFFFFFFFF;
    *energy = (double)raw_energy * g_rapl_config.energy_units;

    return 0;
}

/**
 * Read PP0 (Core) energy
 */
int rapl_v2_read_pp0_energy(int cpu, double *energy)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_pp0) {
        return -1;
    }

    if (msr_read(cpu, MSR_PP0_ENERGY_STATUS, &val) != 0) {
        return -1;
    }

    uint32_t raw_energy = val & 0xFFFFFFFF;
    *energy = (double)raw_energy * g_rapl_config.energy_units;

    return 0;
}

/**
 * Read PP1 (Graphics) energy
 */
int rapl_v2_read_pp1_energy(int cpu, double *energy)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_pp1) {
        return -1;
    }

    if (msr_read(cpu, MSR_PP1_ENERGY_STATUS, &val) != 0) {
        return -1;
    }

    uint32_t raw_energy = val & 0xFFFFFFFF;
    *energy = (double)raw_energy * g_rapl_config.energy_units;

    return 0;
}

/**
 * Read DRAM energy
 */
int rapl_v2_read_dram_energy(int cpu, double *energy)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_dram) {
        return -1;
    }

    if (msr_read(cpu, MSR_DRAM_ENERGY_STATUS, &val) != 0) {
        return -1;
    }

    uint32_t raw_energy = val & 0xFFFFFFFF;
    *energy = (double)raw_energy * g_rapl_config.energy_units;

    return 0;
}

/**
 * Read PSYS (Platform) energy
 */
int rapl_v2_read_psys_energy(int cpu, double *energy)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_psys) {
        return -1;
    }

    if (msr_read(cpu, MSR_PLATFORM_ENERGY_COUNTER, &val) != 0) {
        return -1;
    }

    uint32_t raw_energy = val & 0xFFFFFFFF;
    *energy = (double)raw_energy * g_rapl_config.energy_units;

    return 0;
}

/**
 * Set package power limit
 */
int rapl_v2_set_pkg_power_limit(int cpu, double power_limit)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_pkg) {
        return -1;
    }

    /* Read current power limit */
    if (msr_read(cpu, MSR_PKG_RAPL_POWER_LIMIT, &val) != 0) {
        return -1;
    }

    /* Convert power to raw value */
    uint32_t power_raw = (uint32_t)(power_limit / g_rapl_config.power_units);

    /* Update power limit 1 (bits 0-14) */
    val = (val & ~0x7FFFULL) | (power_raw & 0x7FFF);

    /* Enable limit (bit 15) */
    val |= (1ULL << 15);

    /* Write back */
    if (msr_write(cpu, MSR_PKG_RAPL_POWER_LIMIT, val) != 0) {
        return -1;
    }

    return 0;
}

/**
 * Set DRAM power limit
 */
int rapl_v2_set_dram_power_limit(int cpu, double power_limit)
{
    uint64_t val;

    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    if (!g_rapl_config.has_dram) {
        return -1;
    }

    /* Read current power limit */
    if (msr_read(cpu, MSR_DRAM_POWER_LIMIT, &val) != 0) {
        return -1;
    }

    /* Convert power to raw value */
    uint32_t power_raw = (uint32_t)(power_limit / g_rapl_config.power_units);

    /* Update power limit (bits 0-14) */
    val = (val & ~0x7FFFULL) | (power_raw & 0x7FFF);

    /* Enable limit (bit 15) */
    val |= (1ULL << 15);

    /* Write back */
    if (msr_write(cpu, MSR_DRAM_POWER_LIMIT, val) != 0) {
        return -1;
    }

    return 0;
}

/**
 * Print RAPL configuration
 */
void rapl_v2_print_config(void)
{
    if (!g_rapl_config.initialized) {
        rapl_v2_init();
    }

    printf("RAPL Configuration:\n");
    printf("  CPU Vendor    : %s\n",
           cpu_get_vendor_name(g_rapl_config.cpu_vendor));
    printf("  CPU Model     : %s\n",
           cpu_get_model_name(g_rapl_config.cpu_model));
    printf("  Power Units   : %f W\n", g_rapl_config.power_units);
    printf("  Energy Units  : %f J\n", g_rapl_config.energy_units);
    printf("  Time Units    : %f s\n", g_rapl_config.time_units);
    printf("  Domains:\n");
    printf("    PKG  (Package)  : %s\n", g_rapl_config.has_pkg ? "Yes" : "No");
    printf("    PP0  (Core)     : %s\n", g_rapl_config.has_pp0 ? "Yes" : "No");
    printf("    PP1  (Graphics) : %s\n", g_rapl_config.has_pp1 ? "Yes" : "No");
    printf("    DRAM (Memory)   : %s\n", g_rapl_config.has_dram ? "Yes" : "No");
    printf("    PSYS (Platform) : %s\n", g_rapl_config.has_psys ? "Yes" : "No");
}
