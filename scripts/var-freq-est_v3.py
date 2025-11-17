#!/usr/bin/env python3
"""
Variable Frequency Estimation for PomPP

Estimates optimal CPU frequency based on:
- UBMT table (Unbalanced Micro-Benchmark Table)
- Application data
- Node configuration
- Module power cap

Copyright (c) 2015-2024, The PomPP research team.
Version 3.0 (Python 3 compatible)
"""

import sys
import logging
from typing import List, Tuple

import ric
import machine_v3 as machine
import read

# Configuration
MAX_NITERA = 30

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


def estimate_frequency(
    ubmt_table: str,
    app_data: str,
    pbs_nodefile: str,
    nprocs: int,
    module_pwr_cap: float,
    debug: bool = False
) -> List[int]:
    """
    Estimate optimal frequency for each application section

    Args:
        ubmt_table: Path to UBMT table file
        app_data: Path to application data file
        pbs_nodefile: Path to PBS node file
        nprocs: Number of processes
        module_pwr_cap: Module power cap in Watts
        debug: Enable debug output

    Returns:
        List of frequencies (one per section)
    """
    if debug:
        logger.info(f"ubmt_table       = {ubmt_table}")
        logger.info(f"app_data         = {app_data}")
        logger.info(f"pbs_nodefile     = {pbs_nodefile}")
        logger.info(f"nprocs           = {nprocs}")
        logger.info(f"module power cap = {module_pwr_cap:.3f} W")

    # Get system configuration
    npkgs = machine.get_npkgs()

    # Read UBMT table
    rmaxpkg, rmaxdrm, rminpkg, rmindrm = read.read_ubmt_table(ubmt_table)

    # Read application data
    secnames, app_maxpkg, app_maxdrm, app_minpkg, app_mindrm = \
        read.read_app_data(app_data)
    nsec = len(secnames)

    # Estimate power for each package and section
    app_est_maxpkg = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]
    app_est_maxdrm = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]
    app_est_minpkg = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]
    app_est_mindrm = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]

    for ipkg in range(npkgs):
        if rmaxpkg[ipkg] == 0.0:
            continue

        for isec in range(nsec):
            app_est_maxpkg[ipkg][isec] = rmaxpkg[ipkg] * app_maxpkg[isec]
            app_est_maxdrm[ipkg][isec] = rmaxdrm[ipkg] * app_maxdrm[isec]
            app_est_minpkg[ipkg][isec] = rminpkg[ipkg] * app_minpkg[isec]
            app_est_mindrm[ipkg][isec] = rmindrm[ipkg] * app_mindrm[isec]

    # Get package list
    pkg_list = machine.needed_pkg_list(pbs_nodefile, nprocs)
    Ptot = module_pwr_cap * nprocs

    # Calculate alpha (power scaling factor) for each section
    alpha = [0.0 for _ in range(nsec)]

    for isec in range(nsec):
        Pmax = 0.0
        Pmin = 0.0

        for ipkg in range(npkgs):
            if pkg_list[ipkg] == 1:
                Pmax += app_est_maxpkg[ipkg][isec] + app_est_maxdrm[ipkg][isec]
                Pmin += app_est_minpkg[ipkg][isec] + app_est_mindrm[ipkg][isec]

        # Calculate scaling factor
        if (Pmax - Pmin) != 0:
            alpha[isec] = (Ptot - Pmin) / (Pmax - Pmin)
        else:
            alpha[isec] = 1.0

    # Get frequency limits
    fmax = machine.get_max_freq()
    fmin = machine.get_min_freq()

    # Calculate frequency for each section
    frequencies = []
    for isec in range(nsec):
        freq = int(alpha[isec] * (fmax - fmin) + fmin)

        # Clamp to limits
        if freq > fmax:
            freq = fmax
        if freq < fmin:
            freq = fmin

        frequencies.append(freq)

    return frequencies


def main():
    """Main entry point"""
    debug = False

    # Parse command line arguments
    argc = len(sys.argv)
    if argc < 6:
        print(f"Usage: {sys.argv[0]} ubmt_table app_data pbs_nodefile nprocs module_pwr_cap")
        sys.exit(1)

    ubmt_table = sys.argv[1]
    app_data = sys.argv[2]
    pbs_nodefile = sys.argv[3]
    nprocs = int(sys.argv[4])
    module_pwr_cap = float(sys.argv[5])

    # Estimate frequencies
    frequencies = estimate_frequency(
        ubmt_table,
        app_data,
        pbs_nodefile,
        nprocs,
        module_pwr_cap,
        debug=debug
    )

    # Output frequencies (one per line)
    for freq in frequencies:
        print(f"{freq}")


if __name__ == '__main__':
    main()
