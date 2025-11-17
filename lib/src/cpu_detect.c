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
 * @file cpu_detect.c
 * @brief CPU detection for modern Intel, AMD, and ARM processors
 * @version 2.0
 * @date 2024-11-17
 *
 * This module provides CPU detection capabilities to support power
 * management features across different CPU generations and vendors.
 */

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <cpuid.h>
#include <unistd.h>

#include "cpu_detect.h"

/* Global CPU information */
static cpu_info_t g_cpu_info = {
    .vendor = CPU_VENDOR_UNKNOWN,
    .model = CPU_MODEL_UNKNOWN,
    .family = 0,
    .model_num = 0,
    .stepping = 0,
    .initialized = 0
};

/**
 * Execute CPUID instruction
 */
static void cpuid(uint32_t leaf, uint32_t subleaf,
                  uint32_t *eax, uint32_t *ebx,
                  uint32_t *ecx, uint32_t *edx)
{
    __cpuid_count(leaf, subleaf, *eax, *ebx, *ecx, *edx);
}

/**
 * Detect CPU vendor from CPUID
 */
static cpu_vendor_t detect_vendor(void)
{
    uint32_t eax, ebx, ecx, edx;
    char vendor[13] = {0};

    cpuid(0, 0, &eax, &ebx, &ecx, &edx);

    /* Build vendor string from registers */
    *(uint32_t *)(vendor + 0) = ebx;
    *(uint32_t *)(vendor + 4) = edx;
    *(uint32_t *)(vendor + 8) = ecx;

    if (strcmp(vendor, "GenuineIntel") == 0) {
        return CPU_VENDOR_INTEL;
    } else if (strcmp(vendor, "AuthenticAMD") == 0) {
        return CPU_VENDOR_AMD;
    } else if (strstr(vendor, "ARM") != NULL) {
        return CPU_VENDOR_ARM;
    }

    return CPU_VENDOR_UNKNOWN;
}

/**
 * Detect Intel CPU model from family/model/stepping
 */
static cpu_model_t detect_intel_model(uint8_t family, uint8_t model)
{
    /* Intel uses extended family 6 for modern CPUs */
    if (family != 6) {
        return CPU_MODEL_UNKNOWN;
    }

    /* Map model numbers to CPU generations */
    switch (model) {
        /* Sandy Bridge */
        case 0x2A:  /* Sandy Bridge (desktop/mobile) */
        case 0x2D:  /* Sandy Bridge-EP (server) */
            return CPU_MODEL_SANDY_BRIDGE;

        /* Ivy Bridge */
        case 0x3A:  /* Ivy Bridge (desktop/mobile) */
        case 0x3E:  /* Ivy Bridge-EP (server) */
            return CPU_MODEL_IVY_BRIDGE;

        /* Haswell */
        case 0x3C:  /* Haswell (desktop) */
        case 0x3F:  /* Haswell-E (high-end desktop) */
        case 0x45:  /* Haswell-ULT (mobile) */
        case 0x46:  /* Haswell with GT3e (mobile) */
            return CPU_MODEL_HASWELL;

        /* Broadwell */
        case 0x3D:  /* Broadwell (desktop) */
        case 0x47:  /* Broadwell with GT3e (mobile) */
        case 0x4F:  /* Broadwell-E (server) */
        case 0x56:  /* Broadwell-DE (server) */
            return CPU_MODEL_BROADWELL;

        /* Skylake */
        case 0x4E:  /* Skylake-U/Y (mobile) */
        case 0x5E:  /* Skylake-S/H (desktop/mobile) */
        case 0x55:  /* Skylake-SP/X (server, but could also be Cascade/Cooper/Ice Lake) */
            /* Note: 0x55 is overloaded, need stepping to distinguish */
            return CPU_MODEL_SKYLAKE;

        /* Cascade Lake (same model as Skylake-SP, different stepping) */
        /* Typically stepping >= 5 for Cascade Lake */

        /* Ice Lake */
        case 0x6A:  /* Ice Lake-SP (server) */
        case 0x6C:  /* Ice Lake-D (server) */
        case 0x7D:  /* Ice Lake (client) */
        case 0x7E:  /* Ice Lake (client) */
            return CPU_MODEL_ICE_LAKE;

        /* Sapphire Rapids */
        case 0x8F:  /* Sapphire Rapids-SP */
        case 0xCF:  /* Emerald Rapids can also be 0xCF */
            return CPU_MODEL_SAPPHIRE_RAPIDS;

        /* Emerald Rapids */
        case 0xAD:  /* Emerald Rapids-SP */
            return CPU_MODEL_EMERALD_RAPIDS;

        /* Tiger Lake */
        case 0x8C:  /* Tiger Lake-U */
        case 0x8D:  /* Tiger Lake-H */
            return CPU_MODEL_UNKNOWN; /* Not specifically supported yet */

        /* Alder Lake */
        case 0x97:  /* Alder Lake-S */
        case 0x9A:  /* Alder Lake-P/M */
            return CPU_MODEL_UNKNOWN; /* Not specifically supported yet */

        default:
            return CPU_MODEL_UNKNOWN;
    }
}

/**
 * Detect AMD CPU model
 */
static cpu_model_t detect_amd_model(uint8_t family, uint8_t model)
{
    /* AMD Zen-based processors */
    if (family == 0x17) {  /* Zen, Zen+, Zen 2 */
        if (model >= 0x30 && model <= 0x3F) {
            return CPU_MODEL_AMD_ROME;  /* EPYC Rome (Zen 2) */
        } else if (model >= 0x01 && model <= 0x0F) {
            return CPU_MODEL_AMD_NAPLES;  /* EPYC Naples (Zen) */
        }
    } else if (family == 0x19) {  /* Zen 3, Zen 4 */
        if (model >= 0x00 && model <= 0x0F) {
            return CPU_MODEL_AMD_MILAN;  /* EPYC Milan (Zen 3) */
        } else if (model >= 0x10 && model <= 0x1F) {
            return CPU_MODEL_AMD_GENOA;  /* EPYC Genoa (Zen 4) */
        }
    }

    return CPU_MODEL_UNKNOWN;
}

/**
 * Initialize CPU detection
 */
int cpu_detect_init(void)
{
    uint32_t eax, ebx, ecx, edx;

    if (g_cpu_info.initialized) {
        return 0;  /* Already initialized */
    }

    /* Detect vendor */
    g_cpu_info.vendor = detect_vendor();

    if (g_cpu_info.vendor == CPU_VENDOR_UNKNOWN) {
        fprintf(stderr, "Warning: Unknown CPU vendor\n");
        g_cpu_info.initialized = 1;
        return -1;
    }

    /* Get CPU family, model, stepping */
    cpuid(1, 0, &eax, &ebx, &ecx, &edx);

    g_cpu_info.stepping = eax & 0xF;
    g_cpu_info.model_num = (eax >> 4) & 0xF;
    g_cpu_info.family = (eax >> 8) & 0xF;

    /* Handle extended family/model */
    uint8_t extended_model = (eax >> 16) & 0xF;
    uint8_t extended_family = (eax >> 20) & 0xFF;

    if (g_cpu_info.family == 0xF) {
        g_cpu_info.family += extended_family;
    }

    if (g_cpu_info.family == 0x6 || g_cpu_info.family == 0xF) {
        g_cpu_info.model_num += (extended_model << 4);
    }

    /* Detect specific model */
    if (g_cpu_info.vendor == CPU_VENDOR_INTEL) {
        g_cpu_info.model = detect_intel_model(g_cpu_info.family,
                                               g_cpu_info.model_num);
    } else if (g_cpu_info.vendor == CPU_VENDOR_AMD) {
        g_cpu_info.model = detect_amd_model(g_cpu_info.family,
                                             g_cpu_info.model_num);
    }

    g_cpu_info.initialized = 1;

    return 0;
}

/**
 * Get CPU vendor
 */
cpu_vendor_t cpu_get_vendor(void)
{
    if (!g_cpu_info.initialized) {
        cpu_detect_init();
    }
    return g_cpu_info.vendor;
}

/**
 * Get CPU model
 */
cpu_model_t cpu_get_model(void)
{
    if (!g_cpu_info.initialized) {
        cpu_detect_init();
    }
    return g_cpu_info.model;
}

/**
 * Get CPU information structure
 */
const cpu_info_t* cpu_get_info(void)
{
    if (!g_cpu_info.initialized) {
        cpu_detect_init();
    }
    return &g_cpu_info;
}

/**
 * Check if RAPL is supported
 */
int cpu_has_rapl(void)
{
    uint32_t eax, ebx, ecx, edx;

    if (!g_cpu_info.initialized) {
        cpu_detect_init();
    }

    /* RAPL requires Sandy Bridge or newer for Intel */
    if (g_cpu_info.vendor == CPU_VENDOR_INTEL) {
        /* Check CPUID.06H:ECX.RAPL[bit 3] */
        cpuid(6, 0, &eax, &ebx, &ecx, &edx);
        return (ecx & (1 << 3)) != 0;
    }

    /* AMD RAPL available starting with Zen 2 (Family 17h, Model 30h+) */
    if (g_cpu_info.vendor == CPU_VENDOR_AMD) {
        if (g_cpu_info.family >= 0x17) {
            if (g_cpu_info.family == 0x17 && g_cpu_info.model_num < 0x30) {
                return 0;  /* Zen/Zen+ don't have RAPL */
            }
            return 1;  /* Zen 2 and later have RAPL */
        }
    }

    return 0;
}

/**
 * Get CPU model name string
 */
const char* cpu_get_model_name(cpu_model_t model)
{
    switch (model) {
        case CPU_MODEL_SANDY_BRIDGE:    return "Intel Sandy Bridge";
        case CPU_MODEL_IVY_BRIDGE:      return "Intel Ivy Bridge";
        case CPU_MODEL_HASWELL:         return "Intel Haswell";
        case CPU_MODEL_BROADWELL:       return "Intel Broadwell";
        case CPU_MODEL_SKYLAKE:         return "Intel Skylake";
        case CPU_MODEL_CASCADE_LAKE:    return "Intel Cascade Lake";
        case CPU_MODEL_ICE_LAKE:        return "Intel Ice Lake";
        case CPU_MODEL_SAPPHIRE_RAPIDS: return "Intel Sapphire Rapids";
        case CPU_MODEL_EMERALD_RAPIDS:  return "Intel Emerald Rapids";
        case CPU_MODEL_AMD_NAPLES:      return "AMD EPYC Naples (Zen)";
        case CPU_MODEL_AMD_ROME:        return "AMD EPYC Rome (Zen 2)";
        case CPU_MODEL_AMD_MILAN:       return "AMD EPYC Milan (Zen 3)";
        case CPU_MODEL_AMD_GENOA:       return "AMD EPYC Genoa (Zen 4)";
        default:                        return "Unknown";
    }
}

/**
 * Get CPU vendor name string
 */
const char* cpu_get_vendor_name(cpu_vendor_t vendor)
{
    switch (vendor) {
        case CPU_VENDOR_INTEL:   return "Intel";
        case CPU_VENDOR_AMD:     return "AMD";
        case CPU_VENDOR_ARM:     return "ARM";
        default:                 return "Unknown";
    }
}

/**
 * Print CPU information
 */
void cpu_print_info(void)
{
    const cpu_info_t *info = cpu_get_info();

    printf("CPU Information:\n");
    printf("  Vendor    : %s\n", cpu_get_vendor_name(info->vendor));
    printf("  Model     : %s\n", cpu_get_model_name(info->model));
    printf("  Family    : 0x%X\n", info->family);
    printf("  Model Num : 0x%X\n", info->model_num);
    printf("  Stepping  : %d\n", info->stepping);
    printf("  RAPL      : %s\n", cpu_has_rapl() ? "Supported" : "Not Supported");
}
