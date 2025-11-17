"""
PomPP Scheduler Integration Module

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

from .base_scheduler import SchedulerInterface, JobStatus, JobInfo
from .factory import create_scheduler, detect_scheduler, get_available_schedulers
from .slurm_adapter import SlurmAdapter
from .pbs_adapter import PBSAdapter

__all__ = [
    'SchedulerInterface',
    'JobStatus',
    'JobInfo',
    'create_scheduler',
    'detect_scheduler',
    'get_available_schedulers',
    'SlurmAdapter',
    'PBSAdapter'
]

__version__ = '2.0.0'
