#!/usr/bin/env python3
"""
Scheduler factory for automatic detection and creation

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import logging
from typing import Optional, Dict

from .base_scheduler import SchedulerInterface
from .slurm_adapter import SlurmAdapter
from .pbs_adapter import PBSAdapter

logger = logging.getLogger(__name__)


def detect_scheduler() -> Optional[str]:
    """
    Automatically detect which scheduler is available on the system

    Checks for the presence of scheduler commands in the following order:
    1. Slurm (sbatch)
    2. PBS/PBS Pro (qsub)

    Returns:
        Scheduler name ('slurm', 'pbs') or None if no scheduler detected
    """
    # Try Slurm first (most common on modern HPC systems)
    slurm = SlurmAdapter()
    if slurm.is_available():
        logger.info("Detected Slurm scheduler")
        return 'slurm'

    # Try PBS
    pbs = PBSAdapter()
    if pbs.is_available():
        logger.info("Detected PBS scheduler")
        return 'pbs'

    logger.warning("No supported scheduler detected")
    return None


def create_scheduler(
    scheduler_type: Optional[str] = None,
    config: Optional[Dict] = None
) -> Optional[SchedulerInterface]:
    """
    Create a scheduler adapter instance

    Args:
        scheduler_type: Type of scheduler ('slurm', 'pbs', 'auto')
                       If 'auto' or None, will auto-detect
        config: Optional configuration dictionary for the scheduler

    Returns:
        SchedulerInterface instance or None if no scheduler available

    Raises:
        ValueError: If specified scheduler type is not supported

    Examples:
        # Auto-detect scheduler
        scheduler = create_scheduler()

        # Explicitly use Slurm
        scheduler = create_scheduler('slurm')

        # Use PBS with custom config
        scheduler = create_scheduler('pbs', {
            'qsub_cmd': '/usr/local/bin/qsub'
        })
    """
    # Auto-detect if not specified or if 'auto'
    if scheduler_type is None or scheduler_type.lower() == 'auto':
        scheduler_type = detect_scheduler()
        if scheduler_type is None:
            logger.error("No scheduler detected and no type specified")
            return None

    scheduler_type = scheduler_type.lower()

    # Create appropriate adapter
    if scheduler_type == 'slurm':
        logger.info("Creating Slurm adapter")
        return SlurmAdapter(config)

    elif scheduler_type == 'pbs':
        logger.info("Creating PBS adapter")
        return PBSAdapter(config)

    else:
        raise ValueError(f"Unsupported scheduler type: {scheduler_type}")


def get_available_schedulers() -> Dict[str, bool]:
    """
    Get a dictionary of available schedulers and their availability status

    Returns:
        Dictionary mapping scheduler names to availability (True/False)

    Example:
        {
            'slurm': True,
            'pbs': False
        }
    """
    return {
        'slurm': SlurmAdapter().is_available(),
        'pbs': PBSAdapter().is_available()
    }


def print_scheduler_info():
    """
    Print information about available schedulers to stdout
    """
    available = get_available_schedulers()

    print("Scheduler Availability:")
    print("-" * 40)

    for name, is_available in available.items():
        status = "Available" if is_available else "Not available"
        print(f"  {name.upper():<10} : {status}")

    print("-" * 40)

    detected = detect_scheduler()
    if detected:
        print(f"Auto-detected: {detected.upper()}")
    else:
        print("Auto-detected: None")


if __name__ == '__main__':
    """
    When run as a script, print scheduler information
    """
    logging.basicConfig(
        level=logging.INFO,
        format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
    )

    print_scheduler_info()
