"""
PomPP Power Control Module - Power Knob Manipulation

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

from .frequency import FrequencyControl
from .rapl_control import RAPLControl
from .governor import GovernorControl
from .core_control import CoreControl

__all__ = [
    'FrequencyControl',
    'RAPLControl',
    'GovernorControl',
    'CoreControl'
]

__version__ = '2.0.0'
