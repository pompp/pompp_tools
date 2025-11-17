#!/usr/bin/env python3
"""
Read Utility Module for PomPP

Provides functions to read UBMT tables and application data files.

Copyright (c) 2015-2024, The PomPP research team.
Version 3.0 (Python 3 compatible)
"""

import sys
import logging
from typing import List, Tuple

import machine_v3 as machine

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


def read_ubmt_table(ubmt_file: str) -> Tuple[List[float], List[float], List[float], List[float]]:
    """
    Read UBMT (Unbalanced Micro-Benchmark Table)

    Args:
        ubmt_file: Path to UBMT table file

    Returns:
        Tuple of (pkg_max, drm_max, pkg_min, drm_min) arrays

    Raises:
        SystemExit: If file cannot be opened

    File format:
        pkgid pkg_max drm_max pkg_min drm_min
        0     0.985   0.997   1.012   1.001
        1     1.015   1.003   0.988   0.999
    """
    try:
        with open(ubmt_file, "r") as f:
            npkgs = machine.get_npkgs()
            pkg_max = [0.0 for _ in range(npkgs)]
            drm_max = [0.0 for _ in range(npkgs)]
            pkg_min = [0.0 for _ in range(npkgs)]
            drm_min = [0.0 for _ in range(npkgs)]

            nread = 0
            for line in f:
                toks = line.split()
                if len(toks) < 5:
                    continue

                pkgid = int(toks[0])
                if pkgid >= npkgs:
                    logger.warning(f"Package ID {pkgid} exceeds npkgs {npkgs}")
                    continue

                pkg_max[pkgid] = float(toks[1])
                drm_max[pkgid] = float(toks[2])
                pkg_min[pkgid] = float(toks[3])
                drm_min[pkgid] = float(toks[4])
                nread += 1

            if nread == 0:
                logger.warning(f"No data read from {ubmt_file}")
                pkg_max = []
                drm_max = []
                pkg_min = []
                drm_min = []

            return (pkg_max, drm_max, pkg_min, drm_min)

    except IOError as e:
        logger.error(f"ERROR: in read_ubmt_table: u-bench data ({ubmt_file}) cannot be opened: {e}")
        sys.exit(1)


def read_app_data(app_data: str) -> Tuple[List[str], List[float], List[float], List[float], List[float]]:
    """
    Read application data file

    Args:
        app_data: Path to application data file

    Returns:
        Tuple of (secnames, app_maxpkg, app_maxdrm, app_minpkg, app_mindrm)

    Raises:
        SystemExit: If file cannot be opened

    File format:
        ##S section_name maxpkg maxdrm minpkg mindrm
        ##S init         1.234  0.567  0.987  0.432
        ##S compute      2.345  1.234  1.876  0.987
    """
    # Initialization
    secnames = []
    app_maxpkg = []
    app_maxdrm = []
    app_minpkg = []
    app_mindrm = []

    try:
        with open(app_data, "r") as f:
            for line in f:
                if line.startswith("##S "):
                    toks = line.split()
                    if len(toks) < 6:
                        logger.warning(f"Malformed line in {app_data}: {line.strip()}")
                        continue

                    secnames.append(toks[1])
                    app_maxpkg.append(float(toks[2]))
                    app_maxdrm.append(float(toks[3]))
                    app_minpkg.append(float(toks[4]))
                    app_mindrm.append(float(toks[5]))

        return (secnames, app_maxpkg, app_maxdrm, app_minpkg, app_mindrm)

    except IOError as e:
        logger.error(f"ERROR: Failure to open {app_data}: {e}")
        sys.exit(1)


if __name__ == '__main__':
    """Test module functionality"""
    if len(sys.argv) > 1:
        # Test UBMT table reading
        if sys.argv[1].endswith('ubmt'):
            pkg_max, drm_max, pkg_min, drm_min = read_ubmt_table(sys.argv[1])
            print(f"Read {len(pkg_max)} packages from UBMT table")
            for i, (pmax, dmax, pmin, dmin) in enumerate(zip(pkg_max, drm_max, pkg_min, drm_min)):
                print(f"  Package {i}: max=({pmax:.6f}, {dmax:.6f}), min=({pmin:.6f}, {dmin:.6f})")

        # Test app data reading
        else:
            secnames, app_maxpkg, app_maxdrm, app_minpkg, app_mindrm = read_app_data(sys.argv[1])
            print(f"Read {len(secnames)} sections from app data")
            for i, name in enumerate(secnames):
                print(f"  Section {name}: "
                      f"max=({app_maxpkg[i]:.6f}, {app_maxdrm[i]:.6f}), "
                      f"min=({app_minpkg[i]:.6f}, {app_mindrm[i]:.6f})")
    else:
        print(f"Usage: {sys.argv[0]} <ubmt_table_or_app_data>")
