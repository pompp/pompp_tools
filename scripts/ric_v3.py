#!/usr/bin/env python3
"""
RIC (Runtime Information Collection) Utility Module for PomPP

Provides functions to parse and process runtime information
collected during application execution.

Copyright (c) 2015-2024, The PomPP research team.
Version 3.0 (Python 3 compatible)
"""

import sys
import glob
import logging
from typing import List, Tuple

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)

# Global state
_SECNAMES: List[str] = []
_MAX_NSEC = 64
MAX_NITERA = 32

# Event definitions
_EVENT_NAME0 = [
    "DESC", "NST", "SEC", "STRAT", "END",
    "E-TIME", "PKGCAP", "DRMCAP", "PKGPWR", "PP0PWR",
    "DRMPWR", "FREQ", "LLC_REF", "LLC_MISS", "LD_INST",
    "SR_INST", "SSE_SCD", "SSE_PKD", "256_PKD", "STLIQFUL",
    "INST", "CORE_CYC", "REF_CYC"
]

_EVENT_NAME = [
    "desc", "nest", "sec", "start", "end",
    "etime", "pkgcap", "drmcap", "pkgpwr", "pp0pwr",
    "drmpwr", "freq", "LLC_ref", "LLC_miss", "load",
    "store", "nosimd", "simd2", "simd4", "stall",
    "inst", "cyc", "ref_cyc"
]

_EVENT_TYPE = [
    0, 0, 0, 0, 0,
    0, 1, 1, 1, 1,
    1, 1, 0, 0, 0,
    0, 0, 0, 0, 0,
    0, 0, 0
]

_EVENT_FRAC = [
    0, 0, 0, 3, 3,
    3, 3, 3, 3, 3,
    3, 2, 0, 0, 0,
    0, 0, 0, 0, 0,
    0, 0, 0
]

_EVENT_NEED = [
    0, 0, 0, 0, 0,
    1, 0, 0, 1, 1,
    1, 1, 0, 0, 0,
    0, 0, 0, 0, 0,
    0, 0, 0
]

# Current event configuration
NEVENT = 0
TYPE_NOW = -1
EVENT_POS: List[int] = []
EVENT_NAME: List[str] = []
EVENT_FRAC: List[int] = []
EVENT_TYPE: List[int] = []


def get_max_nsec() -> int:
    """Get maximum number of sections"""
    return _MAX_NSEC


def get_sec_id(secname: str) -> int:
    """
    Get section ID for a section name

    Args:
        secname: Section name

    Returns:
        Section ID (creates new if doesn't exist)

    Raises:
        SystemExit: If too many sections
    """
    global _SECNAMES

    sec_id = -1
    for isec in range(len(_SECNAMES)):
        if secname == _SECNAMES[isec]:
            sec_id = isec
            break

    if sec_id == -1:
        _SECNAMES.append(secname)
        sec_id = len(_SECNAMES) - 1

    if sec_id >= _MAX_NSEC:
        logger.error(f"Too many number of sections ({sec_id})")
        sys.exit(1)

    return sec_id


def get_max_sec_len() -> int:
    """Get maximum section name length"""
    max_len = 0
    for isec in range(len(_SECNAMES)):
        tlen = len(_SECNAMES[isec])
        if tlen > max_len:
            max_len = tlen
    return max_len


def get_sec_names() -> List[str]:
    """Get list of section names"""
    return _SECNAMES


def get_nsec() -> int:
    """Get number of sections"""
    return len(_SECNAMES)


def reset_sec():
    """Reset section names"""
    global _SECNAMES
    _SECNAMES = []


def init_event_list(ntype: int):
    """
    Initialize event list for a specific type

    Args:
        ntype: Event type (1-7)
    """
    global _EVENT_NEED, TYPE_NOW
    global EVENT_NAME, EVENT_POS, EVENT_TYPE, EVENT_FRAC, NEVENT

    if TYPE_NOW != ntype:
        # Configure event needs based on type
        if ntype == 1:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 1, 0, 1, 1,
                1, 1, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0
            ]
        elif ntype == 2:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 0, 0, 1, 1,
                1, 1, 1, 1, 1,
                1, 1, 1, 1, 1,
                1, 1, 0
            ]
        elif ntype == 3:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 0, 0, 1, 0,
                1, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0
            ]
        elif ntype == 4:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 1, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0
            ]
        elif ntype == 5:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 0, 0, 1, 0,
                1, 1, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0
            ]
        elif ntype == 6:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 1, 0, 1, 0,
                1, 1, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0
            ]
        elif ntype == 7:
            _EVENT_NEED = [
                0, 0, 0, 0, 0,
                1, 0, 0, 1, 0,
                1, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                1, 1, 0
            ]

        # Build event lists
        EVENT_POS = []
        EVENT_TYPE = []
        EVENT_FRAC = []
        EVENT_NAME = []

        for ipos in range(len(_EVENT_NEED)):
            if _EVENT_NEED[ipos] == 1:
                event_name = _EVENT_NAME[ipos]
                if event_name == "sec":
                    continue
                EVENT_POS.append(ipos)
                EVENT_TYPE.append(_EVENT_TYPE[ipos])
                EVENT_FRAC.append(_EVENT_FRAC[ipos])
                EVENT_NAME.append(event_name)

        NEVENT = len(EVENT_POS)
        TYPE_NOW = ntype


def get_event_list() -> Tuple[List[int], List[str], List[int], List[int]]:
    """
    Get current event list

    Returns:
        Tuple of (positions, names, fractions, types)
    """
    if NEVENT == 0:
        init_event_list(0)
    return (EVENT_POS, EVENT_NAME, EVENT_FRAC, EVENT_TYPE)


def get_pos(event: str) -> int:
    """
    Get position of an event in the global event list

    Args:
        event: Event name

    Returns:
        Position index or -1 if not found
    """
    for ipos in range(len(_EVENT_NAME)):
        if event == _EVENT_NAME[ipos]:
            return ipos
    return -1


def get_lpos(event: str) -> int:
    """
    Get position of an event in the local event list

    Args:
        event: Event name

    Returns:
        Position index or -1 if not found
    """
    for ipos in range(len(EVENT_NAME)):
        if event == EVENT_NAME[ipos]:
            return ipos
    return -1


def get_nev() -> int:
    """Get number of events"""
    return NEVENT


def get_frac(event: str) -> int:
    """Get fraction value for an event"""
    pos = get_pos(event)
    return _EVENT_FRAC[pos]


def get_sec_file_list(header: str) -> List[str]:
    """
    Get list of section files matching header

    Args:
        header: Header/prefix for section files

    Returns:
        Sorted list of section file paths

    File patterns:
        header-N-M.sec (where N = node ID, M = package ID)
    """
    files = []

    while True:
        tmp = glob.glob(f'{header}-[0-9]-[0-9].sec')
        if len(tmp) > 0:
            tmp.sort()
            files.extend(tmp)
        else:
            break

        tmp = glob.glob(f'{header}-[1-9][0-9]-[0-9].sec')
        if len(tmp) > 0:
            tmp.sort()
            files.extend(tmp)
        else:
            break

        tmp = glob.glob(f'{header}-[1-9][0-9][0-9]-[0-9].sec')
        if len(tmp) > 0:
            tmp.sort()
            files.extend(tmp)
        else:
            break

        tmp = glob.glob(f'{header}-[1-9][0-9][0-9][0-9]-[0-9].sec')
        if len(tmp) > 0:
            tmp.sort()
            files.extend(tmp)
        else:
            break

        tmp = glob.glob(f'{header}-[1-9][0-9][0-9][0-9][0-9]-[0-9].sec')
        if len(tmp) > 0:
            tmp.sort()
            files.extend(tmp)
        else:
            break

        break

    return files


def get_nsec_ric(secfiles: List[str]) -> int:
    """
    Get number of sections from section files

    Args:
        secfiles: List of section file paths

    Returns:
        Number of sections found

    Raises:
        SystemExit: If file cannot be opened
    """
    sec_pos = get_pos("sec")

    for secfile in secfiles:
        try:
            with open(secfile, "r") as f:
                for line in f:
                    if line.startswith("##T "):
                        toks = line.split()
                        secname = toks[sec_pos]
                        secid = get_sec_id(secname)
        except IOError as e:
            logger.error(f"Failure in opening file ({secfile}): {e}")
            sys.exit(1)

    return get_nsec()


def read_data_by_trial(f) -> Tuple[int, List[List[List[float]]]]:
    """
    Read data by trial from file

    Args:
        f: File object

    Returns:
        Tuple of (num_iterations, values[iteration][section][event])
    """
    ev_pos, ev_name, ev_frac, ev_type = get_event_list()
    nev = get_nev()
    sec_pos = get_pos("sec")
    etm_pos = get_pos("etime")
    nsec = get_nsec()

    # Initialize 3D array
    values = [[[0.0 for _ in range(nev)] for _ in range(nsec)] for _ in range(MAX_NITERA)]

    ntmp = 0
    itera = -1

    for line in f:
        if line.startswith("##T "):
            toks = line.split()
            secname = toks[sec_pos]
            etime = float(toks[etm_pos])
            isec = get_sec_id(secname)

            for iev in range(nev):
                ipos = ev_pos[iev]
                val = float(toks[ipos])
                if ev_type[iev] == 1:
                    val *= etime
                values[itera][isec][iev] += val

            ntmp += 1

        elif line.startswith("##C "):
            if itera == -1 or ntmp > 0:
                ntmp = 0
                itera += 1

    if ntmp > 0:
        itera += 1

    nitera = itera
    secnames = get_sec_names()
    etm_pos = get_lpos("etime")

    # Normalize by elapsed time
    for itera in range(nitera):
        for isec in range(nsec):
            etime = values[itera][isec][etm_pos]
            for iev in range(nev):
                if ev_type[iev] == 1:
                    values[itera][isec][iev] /= etime

    return (nitera, values)


def etime_pwrs_freq_by_trial(f) -> Tuple[int, List[List[float]], List[List[float]], List[List[float]], List[List[float]], List[List[float]]]:
    """
    Read elapsed time, power, and frequency data by trial

    Args:
        f: File object

    Returns:
        Tuple of (num_iterations, etimes, pkg_powers, dram_powers, total_powers, frequencies)
    """
    init_event_list(5)
    etm_pos = get_lpos("etime")
    pkg_pos = get_lpos("pkgpwr")
    drm_pos = get_lpos("drmpwr")
    frq_pos = get_lpos("freq")
    nsec = get_nsec()

    nitera, values = read_data_by_trial(f)

    # Initialize arrays
    etms = [[0.0 for _ in range(nsec)] for _ in range(nitera)]
    pkgs = [[0.0 for _ in range(nsec)] for _ in range(nitera)]
    drms = [[0.0 for _ in range(nsec)] for _ in range(nitera)]
    tots = [[0.0 for _ in range(nsec)] for _ in range(nitera)]
    frqs = [[0.0 for _ in range(nsec)] for _ in range(nitera)]

    for itera in range(nitera):
        for isec in range(nsec):
            etms[itera][isec] = values[itera][isec][etm_pos]
            pkgs[itera][isec] = values[itera][isec][pkg_pos]
            drms[itera][isec] = values[itera][isec][drm_pos]
            frqs[itera][isec] = values[itera][isec][frq_pos]
            tots[itera][isec] = (values[itera][isec][pkg_pos] +
                                 values[itera][isec][drm_pos])

    return (nitera, etms, pkgs, drms, tots, frqs)


if __name__ == '__main__':
    """Test module functionality"""
    if NEVENT == 0:
        init_event_list(2)

    event_pos, event_name, event_frac, event_type = get_event_list()
    sec_pos = get_pos("sec")

    print(f"sec= {sec_pos}")
    for iev in range(len(event_pos)):
        print(f"pos={event_pos[iev]:2d}  name={event_name[iev]:8s}  "
              f"frac={event_frac[iev]:d}  type={event_type[iev]:d}")
