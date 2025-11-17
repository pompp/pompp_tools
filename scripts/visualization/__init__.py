"""
PomPP Visualization Module - Power/Performance Visualization

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

from .plotter import Plotter, PlotType
from .dashboard import Dashboard
from .pareto import ParetoFrontier

__all__ = [
    'Plotter',
    'PlotType',
    'Dashboard',
    'ParetoFrontier'
]

__version__ = '2.0.0'
