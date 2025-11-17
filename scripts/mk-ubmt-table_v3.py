#!/usr/bin/env python3
"""
Create UBMT (Unbalanced Micro-Benchmark Table)

Generates a table of power measurements for different packages
based on calibration runs at max and min frequencies.

Copyright (c) 2015-2024, The PomPP research team.
Version 3.0 (Python 3 compatible)
"""

import sys
import logging
from math import fabs
from typing import List, Tuple

import machine_v3 as machine
import ric

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


def read_ave_pwrs_with_freq(
    header: str,
    ifreq: int
) -> Tuple[List[List[float]], List[List[float]]]:
    """
    Read average power measurements at a specific frequency

    Args:
        header: Header/prefix for section files
        ifreq: Frequency (in deciseconds format, e.g., 24 for 2.4 GHz)

    Returns:
        Tuple of (avg_pkg_power, avg_dram_power) for each package and section
    """
    coef = 1.3
    pkg_max = coef * machine.get_tdp_pkg()
    drm_max = coef * machine.get_tdp_drm()

    secfiles = ric.get_sec_file_list(header)
    ric.reset_sec()
    nsec = ric.get_nsec_ric(secfiles)
    npkgs = machine.get_npkgs()
    tfreq = 0.1 * float(ifreq)

    # Initialize arrays
    aves_pkg = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]
    aves_drm = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]

    for secfile in secfiles:
        try:
            with open(secfile, "r") as f:
                pkgid = machine.get_pkgid(f)

                # Reset file position
                f.seek(0)
                nitera, etms, pkgs, drms, tots, frqs = \
                    ric.etime_pwrs_freq_by_trial(f)

                for isec in range(nsec):
                    ave_pkg = 0.0
                    ave_drm = 0.0
                    neff = 0

                    for itera in range(nitera):
                        dif = fabs(tfreq - frqs[itera][isec])
                        if dif < 0.01:
                            pkg = pkgs[itera][isec]
                            drm = drms[itera][isec]

                            if pkg < pkg_max and drm < drm_max:
                                ave_pkg += pkg
                                ave_drm += drm
                                neff += 1
                        else:
                            logger.warning(f"Frequency mismatch: {secfile} iter={itera}")

                    if neff < 1:
                        logger.error(f"No effective data in {secfile}")
                        continue

                    aves_pkg[pkgid][isec] = ave_pkg / float(neff)
                    aves_drm[pkgid][isec] = ave_drm / float(neff)

        except IOError as e:
            logger.error(f"Error opening file {secfile}: {e}")
            sys.exit(1)

    return (aves_pkg, aves_drm)


def calc_effective_ave_pwrs(
    npkgs: int,
    nsec: int,
    pkgs: List[List[float]],
    drms: List[List[float]]
) -> Tuple[List[float], List[float]]:
    """
    Calculate effective average power across packages

    Args:
        npkgs: Number of packages
        nsec: Number of sections
        pkgs: Package power measurements
        drms: DRAM power measurements

    Returns:
        Tuple of (avg_pkg_power, avg_dram_power) for each section
    """
    coef = 1.3
    pkg_max = coef * machine.get_tdp_pkg()
    drm_max = coef * machine.get_tdp_drm()
    pwr_min = 0.5

    aves_pkg = [0.0 for _ in range(nsec)]
    aves_drm = [0.0 for _ in range(nsec)]

    for isec in range(nsec):
        ave_pkg = 0.0
        ave_drm = 0.0
        neff = 0

        for ipkg in range(npkgs):
            pkg = pkgs[ipkg][isec]
            drm = drms[ipkg][isec]

            if pkg > pkg_max:
                logger.error(f"Illegal CPU power ({pkg:.3f})")
                sys.exit(1)
            if drm > drm_max:
                logger.error(f"Illegal DRAM power ({drm:.3f})")
                sys.exit(1)

            if pkg > pwr_min and drm > pwr_min:
                ave_pkg += pkg
                ave_drm += drm
                neff += 1

        if neff == 0:
            logger.error("No effective data")
            sys.exit(1)

        aves_pkg[isec] = ave_pkg / float(neff)
        aves_drm[isec] = ave_drm / float(neff)

    return (aves_pkg, aves_drm)


def create_ubmt_table(
    header_max: str,
    header_min: str,
    table_name: str
) -> None:
    """
    Create UBMT table from calibration data

    Args:
        header_max: Header for max frequency calibration data
        header_min: Header for min frequency calibration data
        table_name: Output table filename
    """
    logger.info(f"nocap header    = {header_max}")
    logger.info(f"min-freq header = {header_min}")
    logger.info(f"ubmt table name = {table_name}")

    # Get frequency limits
    ifreq_max = machine.get_max_freq()
    ifreq_min = machine.get_min_freq()

    # Read power measurements at max and min frequencies
    pkgs_max, drms_max = read_ave_pwrs_with_freq(header_max, ifreq_max)
    pkgs_min, drms_min = read_ave_pwrs_with_freq(header_min, ifreq_min)

    # Get dimensions
    npkgs = machine.get_npkgs()
    nsec = ric.get_nsec()

    # Calculate effective averages
    aves_pkg_max, aves_drm_max = \
        calc_effective_ave_pwrs(npkgs, nsec, pkgs_max, drms_max)
    aves_pkg_min, aves_drm_min = \
        calc_effective_ave_pwrs(npkgs, nsec, pkgs_min, drms_min)

    # Normalize power values (create ratios)
    for isec in range(nsec):
        rave_pkg = 1.0 / aves_pkg_max[isec]
        rave_drm = 1.0 / aves_drm_max[isec]

        for ipkg in range(npkgs):
            pkgs_max[ipkg][isec] *= rave_pkg
            drms_max[ipkg][isec] *= rave_drm

    for isec in range(nsec):
        rave_pkg = 1.0 / aves_pkg_min[isec]
        rave_drm = 1.0 / aves_drm_min[isec]

        for ipkg in range(npkgs):
            pkgs_min[ipkg][isec] *= rave_pkg
            drms_min[ipkg][isec] *= rave_drm

    # Write table to file
    try:
        with open(table_name, "w") as f:
            for ipkg in range(npkgs):
                line = f" {ipkg:6d} {pkgs_max[ipkg][0]:8.6f} {drms_max[ipkg][0]:8.6f} " \
                       f"{pkgs_min[ipkg][0]:8.6f} {drms_min[ipkg][0]:8.6f}\n"
                f.write(line)

        logger.info(f"UBMT table written to {table_name}")

    except IOError as e:
        logger.error(f"Error opening file {table_name}: {e}")
        sys.exit(1)


def main():
    """Main entry point"""
    if len(sys.argv) < 4:
        print(f"Usage: {sys.argv[0]} nocap-header minfreq-header table-name")
        sys.exit(1)

    header_max = sys.argv[1]
    header_min = sys.argv[2]
    table_name = sys.argv[3]

    create_ubmt_table(header_max, header_min, table_name)


if __name__ == '__main__':
    main()
