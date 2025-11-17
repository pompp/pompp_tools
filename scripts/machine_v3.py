#!/usr/bin/env python3
"""
Machine configuration module for PomPP Tools

The PomPP software including libraries and tools is developed by the
PomPP (Power Management Framework for Post-Petascale Supercomputers)
research project supported by the JST, CREST research program.

Copyright (c) 2015-2024, The PomPP research team.

Version 2.0 - Modernized for Python 3 with enhanced CPU detection
"""

import sys
import os
import logging
import platform
import subprocess
from pathlib import Path
from typing import List, Optional, Tuple
from dataclasses import dataclass
from enum import Enum

# Setup logging
logger = logging.getLogger(__name__)


class CPUVendor(Enum):
    """CPU Vendor enumeration"""
    INTEL = "Intel"
    AMD = "AMD"
    ARM = "ARM"
    UNKNOWN = "Unknown"


class CPUModel(Enum):
    """Intel CPU Model enumeration"""
    SANDY_BRIDGE = "Sandy Bridge"
    IVY_BRIDGE = "Ivy Bridge"
    HASWELL = "Haswell"
    BROADWELL = "Broadwell"
    SKYLAKE = "Skylake"
    CASCADE_LAKE = "Cascade Lake"
    ICE_LAKE = "Ice Lake"
    SAPPHIRE_RAPIDS = "Sapphire Rapids"
    EMERALD_RAPIDS = "Emerald Rapids"
    UNKNOWN = "Unknown"


@dataclass
class MachineConfig:
    """Machine configuration data class"""
    npkgs_per_node: int = 0      # No. sockets per node
    ncores_per_pkg: int = 0      # No. cores per socket
    nnodes: int = 0              # Total nodes
    max_freq: int = 0            # Max frequency (100MHz units)
    min_freq: int = 0            # Min frequency (100MHz units)
    pkg_tdp: float = 0.0         # CPU TDP (Watts)
    drm_tdp: float = 0.0         # DRAM TDP (Watts)
    pkg_min: float = 0.0         # Min CPU power (Watts)
    drm_min: float = 0.0         # Min DRAM power (Watts)
    module_min: float = 0.0      # Min module power (Watts)
    cpu_vendor: CPUVendor = CPUVendor.UNKNOWN
    cpu_model: CPUModel = CPUModel.UNKNOWN
    initialized: bool = False


# Global configuration instance
_config = MachineConfig()


def detect_cpu_vendor() -> CPUVendor:
    """
    Detect CPU vendor from /proc/cpuinfo

    Returns:
        CPUVendor enum
    """
    try:
        with open('/proc/cpuinfo', 'r') as f:
            for line in f:
                if line.startswith('vendor_id'):
                    vendor = line.split(':')[1].strip()
                    if 'Intel' in vendor or 'GenuineIntel' in vendor:
                        return CPUVendor.INTEL
                    elif 'AMD' in vendor or 'AuthenticAMD' in vendor:
                        return CPUVendor.AMD
                    elif 'ARM' in vendor:
                        return CPUVendor.ARM
                    break
    except IOError:
        logger.warning("Could not read /proc/cpuinfo for CPU detection")

    return CPUVendor.UNKNOWN


def detect_intel_cpu_model() -> CPUModel:
    """
    Detect Intel CPU model from model number

    Returns:
        CPUModel enum for Intel CPUs
    """
    try:
        with open('/proc/cpuinfo', 'r') as f:
            model_num = None
            for line in f:
                if line.startswith('model') and not line.startswith('model name'):
                    model_num = int(line.split(':')[1].strip())
                    break

            if model_num is not None:
                # Intel CPU model numbers
                if model_num in [42, 45]:  # 0x2A, 0x2D
                    return CPUModel.SANDY_BRIDGE
                elif model_num in [58, 62]:  # 0x3A, 0x3E
                    return CPUModel.IVY_BRIDGE
                elif model_num in [60, 63, 69, 70]:  # 0x3C, 0x3F, 0x45, 0x46
                    return CPUModel.HASWELL
                elif model_num in [61, 71, 79, 86]:  # 0x3D, 0x47, 0x4F, 0x56
                    return CPUModel.BROADWELL
                elif model_num in [78, 85, 94]:  # 0x4E, 0x55, 0x5E
                    return CPUModel.SKYLAKE
                elif model_num == 85:  # Could be Cascade Lake
                    return CPUModel.CASCADE_LAKE
                elif model_num in [106, 108]:  # 0x6A, 0x6C
                    return CPUModel.ICE_LAKE
                elif model_num in [143, 207]:  # 0x8F, 0xCF
                    return CPUModel.SAPPHIRE_RAPIDS
                elif model_num == 173:  # 0xAD
                    return CPUModel.EMERALD_RAPIDS

    except (IOError, ValueError) as e:
        logger.warning(f"Error detecting Intel CPU model: {e}")

    return CPUModel.UNKNOWN


def init_machine(config_file: Optional[str] = None) -> None:
    """
    Initialize machine configuration from config file

    Args:
        config_file: Path to machine.conf file. If None, uses TOPDIR/etc/machine.conf

    Raises:
        IOError: If config file cannot be read
        ValueError: If configuration values are invalid
    """
    global _config

    if _config.initialized:
        logger.debug("Machine already initialized")
        return

    # Determine config file path
    if config_file is None:
        topdir = os.getenv('POMPP_TOOLS_HOME', 'TOPDIR')
        config_file = f"{topdir}/etc/machine.conf"

    logger.info(f"Reading machine configuration from: {config_file}")

    # Read configuration file
    try:
        with open(config_file, 'r') as f:
            for line in f:
                line = line.strip()
                if not line or line.startswith('#'):
                    continue

                line = line.replace('=', ' ')
                tokens = line.split()
                if len(tokens) < 2:
                    continue

                key = tokens[0]
                value = tokens[1]

                if key.startswith("POMPP_NPKGS_PER_NODE"):
                    _config.npkgs_per_node = int(value)
                elif key.startswith("POMPP_NCORES_PER_PKG"):
                    _config.ncores_per_pkg = int(value)
                elif key.startswith("POMPP_TOTAL_NODES"):
                    _config.nnodes = int(value)
                elif key.startswith("POMPP_MAX_FREQ"):
                    _config.max_freq = int(value)
                elif key.startswith("POMPP_MIN_FREQ"):
                    _config.min_freq = int(value)
                elif key.startswith("POMPP_PKG_TDP"):
                    _config.pkg_tdp = float(value)
                elif key.startswith("POMPP_DRAM_TDP"):
                    _config.drm_tdp = float(value)
                elif key.startswith("POMPP_PKG_MIN"):
                    _config.pkg_min = float(value)
                elif key.startswith("POMPP_DRAM_MIN"):
                    _config.drm_min = float(value)
                elif key.startswith("POMPP_MODULE_MIN"):
                    _config.module_min = float(value)

    except IOError as e:
        error_msg = f"ERROR: Failed to open config file {config_file}: {e}"
        logger.error(error_msg)
        raise IOError(error_msg)

    # Detect CPU information
    _config.cpu_vendor = detect_cpu_vendor()
    if _config.cpu_vendor == CPUVendor.INTEL:
        _config.cpu_model = detect_intel_cpu_model()

    logger.info(f"Detected CPU: {_config.cpu_vendor.value} {_config.cpu_model.value}")

    # Validate configuration
    errors = []

    if _config.npkgs_per_node < 1:
        errors.append(f"Illegal NPKGS_PER_NODE={_config.npkgs_per_node}")
    if _config.ncores_per_pkg < 1:
        errors.append(f"Illegal NCORES_PER_PKG={_config.ncores_per_pkg}")
    if _config.nnodes < 1:
        errors.append(f"Illegal NNODES={_config.nnodes}")
    if _config.max_freq < 1:
        errors.append(f"Illegal MAX_FREQ={_config.max_freq}")
    if _config.min_freq < 1:
        errors.append(f"Illegal MIN_FREQ={_config.min_freq}")
    if _config.min_freq > _config.max_freq:
        errors.append(f"MIN_FREQ is greater than MAX_FREQ ({_config.min_freq} vs {_config.max_freq})")
    if _config.pkg_tdp < 0.1:
        errors.append(f"Illegal PKG_TDP={_config.pkg_tdp:.3f}")
    if _config.drm_tdp < 0.1:
        errors.append(f"Illegal DRM_TDP={_config.drm_tdp:.3f}")
    if _config.pkg_min < 0.1:
        errors.append(f"Illegal PKG_MIN={_config.pkg_min:.3f}")
    if _config.drm_min < 0.1:
        errors.append(f"Illegal DRM_MIN={_config.drm_min:.3f}")
    if _config.pkg_min > _config.pkg_tdp:
        errors.append("PKG_MIN is greater than PKG_TDP")
    if _config.drm_min > _config.drm_tdp:
        errors.append("DRM_MIN is greater than DRM_TDP")
    if _config.module_min < 0.1:
        errors.append(f"Illegal MODULE_MIN={_config.module_min:.3f}")

    if errors:
        error_msg = "ERROR: Invalid configuration:\n  " + "\n  ".join(errors)
        logger.error(error_msg)
        raise ValueError(error_msg)

    _config.initialized = True
    logger.info("Machine configuration initialized successfully")


# Accessor functions
def get_tdp_pkg() -> float:
    """Get CPU package TDP"""
    init_machine()
    return _config.pkg_tdp


def get_tdp_drm() -> float:
    """Get DRAM TDP"""
    init_machine()
    return _config.drm_tdp


def get_min_drm() -> float:
    """Get minimum DRAM power"""
    init_machine()
    return _config.drm_min


def get_min_pkg() -> float:
    """Get minimum CPU package power"""
    init_machine()
    return _config.pkg_min


def get_min_module() -> float:
    """Get minimum module power"""
    init_machine()
    return _config.module_min


def get_npkgs_per_node() -> int:
    """Get number of packages (sockets) per node"""
    init_machine()
    return _config.npkgs_per_node


def get_nnodes() -> int:
    """Get total number of nodes"""
    init_machine()
    return _config.nnodes


def get_ncores_per_pkg() -> int:
    """Get number of cores per package"""
    init_machine()
    return _config.ncores_per_pkg


def get_npkgs() -> int:
    """Get total number of packages in system"""
    init_machine()
    return _config.npkgs_per_node * _config.nnodes


def get_max_freq() -> int:
    """Get maximum CPU frequency (100MHz units)"""
    init_machine()
    return _config.max_freq


def get_min_freq() -> int:
    """Get minimum CPU frequency (100MHz units)"""
    init_machine()
    return _config.min_freq


def get_cpu_vendor() -> CPUVendor:
    """Get detected CPU vendor"""
    init_machine()
    return _config.cpu_vendor


def get_cpu_model() -> CPUModel:
    """Get detected CPU model (Intel only)"""
    init_machine()
    return _config.cpu_model


def get_node_number(hostname: str) -> int:
    """
    Extract node number from hostname

    Note: This is system-specific. Default implementation assumes
    HA8000K naming convention (last 3 chars are node number).
    Override this function for different systems.

    Args:
        hostname: Node hostname

    Returns:
        Node ID (0-indexed)
    """
    try:
        # Default: HA8000K system (characters 6-9 are node number)
        snid = hostname[6:9]
        nid = int(snid) - 1
        return nid
    except (IndexError, ValueError):
        logger.warning(f"Could not parse node number from hostname: {hostname}")
        logger.warning("Using default node 0. Override get_node_number() for your system.")
        return 0


def get_pkg_id(cline: str) -> int:
    """
    Extract package ID from command line

    Args:
        cline: Command line string

    Returns:
        Global package ID
    """
    npkgs_per_node = get_npkgs_per_node()
    tokens = cline.split()
    hostname = tokens[8]
    local_pkg_id = int(tokens[6])
    node_id = get_node_number(hostname)
    pkg_id = node_id * npkgs_per_node + local_pkg_id
    return pkg_id


def get_pkgid(f) -> int:
    """
    Determine package ID from file

    Args:
        f: File object to read

    Returns:
        Package ID

    Raises:
        ValueError: If package ID cannot be determined
    """
    pkgid = -1
    f.seek(0)
    for line in f:
        if line.startswith("##C "):
            pkgid = get_pkg_id(line)

    if pkgid < 0:
        raise ValueError("ERROR: No data to determine module ID")

    return pkgid


def needed_pkg_list(pbs_nodefile: str, nprocs: int) -> List[int]:
    """
    Determine which packages are needed for a job

    Args:
        pbs_nodefile: Path to PBS nodefile
        nprocs: Number of processes

    Returns:
        List where pkg_list[i]=1 if package i is used, 0 otherwise

    Raises:
        IOError: If nodefile cannot be read
    """
    try:
        with open(pbs_nodefile, 'r') as f:
            npkgs_per_node = get_npkgs_per_node()
            npkgs = get_npkgs()
            pkg_list = [0 for _ in range(npkgs)]

            iproc = 0
            for line in f:
                lpkgid = iproc % npkgs_per_node
                nodeid = get_node_number(line.strip())
                pkgid = nodeid * npkgs_per_node + lpkgid
                pkg_list[pkgid] = 1
                iproc += 1
                if iproc >= nprocs:
                    break

            return pkg_list

    except IOError as e:
        error_msg = f"ERROR in needed_pkg_list: PBS_NODEFILE cannot be opened: {e}"
        logger.error(error_msg)
        raise IOError(error_msg)


def print_config_summary() -> None:
    """Print configuration summary"""
    init_machine()

    print(f"CPU Vendor              : {_config.cpu_vendor.value}")
    print(f"CPU Model               : {_config.cpu_model.value}")
    print(f"TDP of CPU              : {get_tdp_pkg():.2f} W")
    print(f"TDP of DRAM             : {get_tdp_drm():.2f} W")
    print(f"Min power of CPU        : {get_min_pkg():.2f} W")
    print(f"Min power of DRAM       : {get_min_drm():.2f} W")
    print(f"Min module power        : {get_min_module():.2f} W")
    print(f"# of pkgs per node      : {get_npkgs_per_node()}")
    print(f"# of pkgs in system     : {get_npkgs()}")
    print(f"# of nodes in system    : {get_nnodes()}")
    print(f"# of cores per CPU      : {get_ncores_per_pkg()}")
    print(f"Max CPU clock frequency : {get_max_freq()} (100MHz)")
    print(f"Min CPU clock frequency : {get_min_freq()} (100MHz)")


def main():
    """Main entry point for command-line usage"""
    import argparse

    parser = argparse.ArgumentParser(
        description="PomPP Machine Configuration Utility v2.0")
    parser.add_argument('element', nargs='?',
                       help='Configuration element to query')
    parser.add_argument('--debug', action='store_true',
                       help='Print full configuration')
    parser.add_argument('--config', type=str,
                       help='Path to machine.conf file')

    args = parser.parse_args()

    # Setup logging for command-line use
    logging.basicConfig(level=logging.INFO if args.debug else logging.WARNING,
                       format='[%(levelname)s] %(message)s')

    try:
        init_machine(args.config)

        if args.debug or not args.element:
            print_config_summary()
        else:
            element = args.element.lower()
            if element == "pkg_tdp":
                print(f"{get_tdp_pkg():.3f}")
            elif element == "pkg_min":
                print(f"{get_min_pkg():.3f}")
            elif element == "drm_tdp":
                print(f"{get_tdp_drm():.3f}")
            elif element == "drm_min":
                print(f"{get_min_drm():.3f}")
            elif element == "module_min":
                print(f"{get_min_module():.3f}")
            elif element == "npkgs_per_node":
                print(get_npkgs_per_node())
            elif element == "ncores_per_pkg":
                print(get_ncores_per_pkg())
            elif element == "nnodes":
                print(get_nnodes())
            elif element == "freq_max":
                print(get_max_freq())
            elif element == "freq_min":
                print(get_min_freq())
            elif element == "cpu_vendor":
                print(_config.cpu_vendor.value)
            elif element == "cpu_model":
                print(_config.cpu_model.value)
            else:
                print("-1")

    except (IOError, ValueError) as e:
        print(f"Error: {e}", file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    main()
