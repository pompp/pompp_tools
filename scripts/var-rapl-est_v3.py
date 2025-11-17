#!/usr/bin/env python3
"""
The PomPP software including libraries and tools is developed by the
PomPP (Power Management Framework for Post-Petascale Supercomputers)
research project supported by the JST, CREST research program.
The copyrights for code used under license from other parties are
included in the corresponding files.

Copyright (c) 2015-2024, The PomPP research team.

Version 2.0 - Modernized for Python 3
"""

import sys
import logging
from typing import List, Tuple

try:
    import ric
    import machine
    import read
except ImportError as e:
    print(f"Error importing PomPP modules: {e}", file=sys.stderr)
    print("Ensure PYTHONPATH includes PomPP scripts directory", file=sys.stderr)
    sys.exit(1)

MAX_NITERA = 30

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='[%(asctime)s] [%(levelname)s] %(message)s',
    datefmt='%Y-%m-%d %H:%M:%S'
)
logger = logging.getLogger(__name__)


def estimate_rapl_power(ubmt_table: str, app_data: str, pbs_nodefile: str,
                        nprocs: int, module_pwr_cap: float,
                        conf_header: str, debug: bool = True) -> None:
    """
    Estimate and configure RAPL power settings for application execution

    Args:
        ubmt_table: Path to micro-benchmark power variation table
        app_data: Path to application power data
        pbs_nodefile: Path to PBS nodefile with node assignments
        nprocs: Number of processes
        module_pwr_cap: Module power cap in Watts
        conf_header: Configuration file prefix
        debug: Enable debug output
    """
    if debug:
        logger.info(f"ubmt_table       = {ubmt_table}")
        logger.info(f"app_data         = {app_data}")
        logger.info(f"pbs_nodefile     = {pbs_nodefile}")
        logger.info(f"nprocs           = {nprocs}")
        logger.info(f"module power cap = {module_pwr_cap:7.3f} W")
        logger.info(f"config header    = {conf_header}")

    try:
        # Get number of packages
        npkgs = machine.get_npkgs()
        logger.info(f"Number of packages: {npkgs}")

        # Read power variation table
        (rmaxpkg, rmaxdrm, rminpkg, rmindrm) = read.read_ubmt_table(ubmt_table)

        # Read application power data
        (secnames, app_maxpkg, app_maxdrm, app_minpkg, app_mindrm) = \
            read.read_app_data(app_data)

        nsec = len(secnames)
        if nsec < 1:
            logger.error(f"ERROR: Illegal # of sections ({nsec})")
            sys.exit(1)

        logger.info(f"Number of sections: {nsec}")

        # Estimate power for each package and section
        app_est_maxpkg = [[0.0 for isec in range(nsec)] for ipkg in range(npkgs)]
        app_est_maxdrm = [[0.0 for isec in range(nsec)] for ipkg in range(npkgs)]
        app_est_minpkg = [[0.0 for isec in range(nsec)] for ipkg in range(npkgs)]
        app_est_mindrm = [[0.0 for isec in range(nsec)] for ipkg in range(npkgs)]

        for ipkg in range(npkgs):
            for isec in range(nsec):
                app_est_maxpkg[ipkg][isec] = rmaxpkg[ipkg] * app_maxpkg[isec]
                app_est_maxdrm[ipkg][isec] = rmaxdrm[ipkg] * app_maxdrm[isec]
                app_est_minpkg[ipkg][isec] = rminpkg[ipkg] * app_minpkg[isec]
                app_est_mindrm[ipkg][isec] = rmindrm[ipkg] * app_mindrm[isec]

        # Get package list and calculate alpha values
        pkg_list = machine.needed_pkg_list(pbs_nodefile, nprocs)
        Ptot = module_pwr_cap * nprocs
        alpha = [0.0 for isec in range(nsec)]

        for isec in range(nsec):
            Pmax = 0.0
            Pmin = 0.0
            for ipkg in range(npkgs):
                if pkg_list[ipkg] == 1:
                    Pmax += app_est_maxpkg[ipkg][isec] + app_est_maxdrm[ipkg][isec]
                    Pmin += app_est_minpkg[ipkg][isec] + app_est_mindrm[ipkg][isec]

            # Calculate alpha (power scaling factor)
            if Pmax > Pmin:
                alpha[isec] = (Ptot - Pmin) / (Pmax - Pmin)
            else:
                alpha[isec] = 1.0
                logger.warning(f"Section {isec}: Pmax == Pmin, setting alpha to 1.0")

        # Get TDP values
        cpu_max = machine.get_tdp_pkg()
        cpu_min = machine.get_min_pkg()
        drm_max = machine.get_tdp_drm()
        drm_min = machine.get_min_drm()
        pwr_max = cpu_max + drm_max
        pwr_min = cpu_min + drm_min

        # Calculate default CPU power
        alpha0 = (module_pwr_cap - pwr_min) / (pwr_max - pwr_min)
        if alpha0 >= 1.0:
            alpha0 = 1.0
        cpu_default = alpha0 * (cpu_max - cpu_min) + cpu_min
        cpu_default = int(cpu_default * 8.0) * 0.125

        logger.info(f"Default CPU power: {cpu_default:.3f} W")

        # Generate configuration files for each package
        for ipkg in range(npkgs):
            if pkg_list[ipkg] == 0:
                continue

            confname = f"{conf_header}-{ipkg}.conf"
            logger.info(f"Generating config: {confname}")

            try:
                with open(confname, "w") as f:
                    f.write("# Config automatically generated by var_rapl_est.py v2.0\n")
                    f.write(f"# Generated: {sys.argv}\n")
                    f.write("#-k cpu\n")
                    f.write(f"#-d {cpu_default:.3f}\n")

                    for isec in range(nsec):
                        cpu = alpha[isec] * \
                              (app_est_maxpkg[ipkg][isec] - app_est_minpkg[ipkg][isec]) \
                              + app_est_minpkg[ipkg][isec]
                        cpu = (int(cpu * 8.0)) * 0.125

                        # Cap at maximum
                        if cpu > 130.0:
                            cpu = 130.0

                        f.write(f"#-s {secnames[isec]} {cpu:7.3f}\n")

                        if debug:
                            print(f" {ipkg:4d} {secnames[isec]:8s} {cpu:7.3f}")

                logger.info(f"Successfully wrote {confname}")

            except IOError as e:
                logger.error(f"ERROR: Cannot open file {confname} for writing: {e}")
                sys.exit(1)

    except Exception as e:
        logger.error(f"Error during power estimation: {e}", exc_info=True)
        sys.exit(1)


def main():
    """Main entry point"""
    argc = len(sys.argv)
    if argc < 7:
        print(f"Usage: {sys.argv[0]} ubmt_table app_data pbs_nodefile "
              f"nprocs module_pwr_cap conf-header",
              file=sys.stderr)
        print("\nArguments:", file=sys.stderr)
        print("  ubmt_table      : Path to micro-benchmark power variation table",
              file=sys.stderr)
        print("  app_data        : Path to application power profile data",
              file=sys.stderr)
        print("  pbs_nodefile    : Path to node list file", file=sys.stderr)
        print("  nprocs          : Number of MPI processes", file=sys.stderr)
        print("  module_pwr_cap  : Module power cap in Watts", file=sys.stderr)
        print("  conf_header     : Prefix for generated config files",
              file=sys.stderr)
        sys.exit(1)

    ubmt_table = sys.argv[1]
    app_data = sys.argv[2]
    pbs_nodefile = sys.argv[3]
    nprocs = int(sys.argv[4])
    module_pwr_cap = float(sys.argv[5])
    conf_header = sys.argv[6]

    # Enable debug from environment variable
    debug = sys.getenv('POMPP_DEBUG', '1') == '1'

    estimate_rapl_power(ubmt_table, app_data, pbs_nodefile,
                       nprocs, module_pwr_cap, conf_header, debug)


if __name__ == '__main__':
    main()
