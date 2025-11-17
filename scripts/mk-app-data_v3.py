#!/usr/bin/env python3
"""
Create Application Data

Generates application-specific power characteristics by comparing
power measurements at max and min frequencies against UBMT table.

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


def read_average(fin, nsec: int) -> Tuple[int, int, List[List[float]]]:
    """
    Read and average performance counter data

    Args:
        fin: Input file object
        nsec: Number of sections

    Returns:
        Tuple of (num_sections, num_events, average_values)
    """
    ev_pos, ev_name, ev_frac, ev_type = ric.get_event_list()
    nev = len(ev_pos)
    sec_pos = ric.get_pos("sec")
    etm_pos = ric.get_pos("etime")

    # Initialize 3D array: [iteration][section][event]
    VALUES = [[[0.0 for _ in range(nev)] for _ in range(nsec)] for _ in range(MAX_NITERA)]

    ntmp = 0
    itera = -1

    for line in fin:
        if line.startswith("##T "):
            toks = line.split()
            secname = toks[sec_pos]
            etime = float(toks[etm_pos])
            isec = ric.get_sec_id(secname)

            for iev in range(nev):
                ipos = ev_pos[iev]
                val = float(toks[ipos])
                if ev_type[iev] == 1:
                    val *= etime
                VALUES[itera][isec][iev] += val

            ntmp += 1

        elif line.startswith("##C "):
            if itera == -1 or ntmp > 0:
                ntmp = 0
                itera += 1

    if ntmp > 0:
        itera += 1

    nitera = itera
    secnames = ric.get_sec_names()
    etm_pos = ric.get_lpos("etime")

    # Normalize by elapsed time
    for itera in range(nitera):
        for isec in range(nsec):
            etime = VALUES[itera][isec][etm_pos]
            for iev in range(nev):
                if ev_type[iev] == 1:
                    VALUES[itera][isec][iev] /= etime

    # Calculate averages
    aves = [[0.0 for _ in range(nev)] for _ in range(nsec)]

    for itera in range(nitera):
        for isec in range(nsec):
            for iev in range(nev):
                aves[isec][iev] += VALUES[itera][isec][iev]

    for isec in range(nsec):
        for iev in range(nev):
            aves[isec][iev] /= nitera

    return (nsec, nev, aves)


def read_powers_all(
    header: str,
    nsec: int,
    npkgs: int
) -> Tuple[List[List[float]], List[List[float]]]:
    """
    Read power measurements from all section files

    Args:
        header: Header/prefix for section files
        nsec: Number of sections
        npkgs: Number of packages

    Returns:
        Tuple of (pkg_power, dram_power) for each package and section
    """
    ric.init_event_list(3)
    pkgpwr_pos = ric.get_lpos("pkgpwr")
    drmpwr_pos = ric.get_lpos("drmpwr")
    secfiles = ric.get_sec_file_list(header)

    pkgpwr = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]
    drmpwr = [[0.0 for _ in range(nsec)] for _ in range(npkgs)]

    for secfile in secfiles:
        with open(secfile) as f:
            # Get package ID from file
            pkg_id = None
            for line in f:
                if line.startswith("##C "):
                    pkg_id = machine.get_pkg_id(line)
                    break

            # Reset to beginning and read averages
            f.seek(0)
            lnsec, lnev, lpwr = read_average(f, nsec)

            for isec in range(nsec):
                pkgpwr[pkg_id][isec] = lpwr[isec][pkgpwr_pos]
                drmpwr[pkg_id][isec] = lpwr[isec][drmpwr_pos]

    return (pkgpwr, drmpwr)


def create_app_data(
    ubmt_table: str,
    app_max_header: str,
    app_min_header: str,
    debug: bool = False
) -> None:
    """
    Create application data from UBMT table and app measurements

    Args:
        ubmt_table: Path to UBMT table
        app_max_header: Header for max frequency app data
        app_min_header: Header for min frequency app data
        debug: Enable debug output
    """
    if debug:
        logger.info(f"ubmt_table       = {ubmt_table}")
        logger.info(f"app_max_header   = {app_max_header}")
        logger.info(f"app_min_header   = {app_min_header}")

    # Get system configuration
    npkgs = machine.get_npkgs()

    # Read UBMT table
    rmaxpkg, rmaxdrm, rminpkg, rmindrm = read.read_ubmt_table(ubmt_table)

    # Get section information
    secfiles = ric.get_sec_file_list(app_max_header)
    ric.reset_sec()
    nsec = ric.get_nsec_ric(secfiles)
    secnames = ric.get_sec_names()

    # Read application power measurements
    app_maxpkg, app_maxdrm = read_powers_all(app_max_header, nsec, npkgs)
    app_minpkg, app_mindrm = read_powers_all(app_min_header, nsec, npkgs)

    # Initialize average arrays
    ave_ref_maxpkg = [0.0 for _ in range(nsec)]
    ave_ref_maxdrm = [0.0 for _ in range(nsec)]
    ave_ref_minpkg = [0.0 for _ in range(nsec)]
    ave_ref_mindrm = [0.0 for _ in range(nsec)]
    ave_app_maxpkg = [0.0 for _ in range(nsec)]
    ave_app_maxdrm = [0.0 for _ in range(nsec)]
    ave_app_minpkg = [0.0 for _ in range(nsec)]
    ave_app_mindrm = [0.0 for _ in range(nsec)]

    # Calculate averages across packages
    for ipkg in range(npkgs):
        for isec in range(nsec):
            if app_maxpkg[ipkg][isec] > 0.0 and app_minpkg[ipkg][isec] > 0.0:
                if rmaxpkg[ipkg] == 0.0 or rminpkg[ipkg] == 0:
                    logger.error(f"No reference data for pkg={ipkg}")
                    print("0")
                    sys.exit(3)

                ave_ref_maxpkg[isec] += rmaxpkg[ipkg]
                ave_ref_maxdrm[isec] += rmaxdrm[ipkg]
                ave_ref_minpkg[isec] += rminpkg[ipkg]
                ave_ref_mindrm[isec] += rmindrm[ipkg]
                ave_app_maxpkg[isec] += app_maxpkg[ipkg][isec]
                ave_app_maxdrm[isec] += app_maxdrm[ipkg][isec]
                ave_app_minpkg[isec] += app_minpkg[ipkg][isec]
                ave_app_mindrm[isec] += app_mindrm[ipkg][isec]

    # Normalize by reference values
    for isec in range(nsec):
        ave_app_maxpkg[isec] /= ave_ref_maxpkg[isec]
        ave_app_maxdrm[isec] /= ave_ref_maxdrm[isec]
        ave_app_minpkg[isec] /= ave_ref_minpkg[isec]
        ave_app_mindrm[isec] /= ave_ref_mindrm[isec]

    # Calculate max string length for formatting
    maxstrlen = len(secnames[0])
    for isec in range(1, nsec):
        strlen = len(secnames[isec])
        if strlen > maxstrlen:
            maxstrlen = strlen

    # Output results
    for isec in range(nsec):
        print(f"##S {secnames[isec]:>{maxstrlen}} "
              f"{ave_app_maxpkg[isec]:10.6f} {ave_app_maxdrm[isec]:10.6f}  "
              f"{ave_app_minpkg[isec]:10.6f} {ave_app_mindrm[isec]:10.6f}")


def main():
    """Main entry point"""
    debug = False

    # Parse command line arguments
    argc = len(sys.argv)
    if argc < 4:
        print(f"Usage: {sys.argv[0]} ubmt_table app_max app_min")
        sys.exit(1)

    ubmt_table = sys.argv[1]
    app_max_header = sys.argv[2]
    app_min_header = sys.argv[3]

    create_app_data(ubmt_table, app_max_header, app_min_header, debug=debug)


if __name__ == '__main__':
    main()
