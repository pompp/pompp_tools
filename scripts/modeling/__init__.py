"""
PomPP Modeling Module - Performance/Power Modeling

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

from .model_trainer import ModelTrainer, ModelType
from .predictor import Predictor
from .evaluator import ModelEvaluator
from .data_collector import DataCollector

__all__ = [
    'ModelTrainer',
    'ModelType',
    'Predictor',
    'ModelEvaluator',
    'DataCollector'
]

__version__ = '2.0.0'
