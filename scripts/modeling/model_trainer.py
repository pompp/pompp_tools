#!/usr/bin/env python3
"""
Model training for power/performance prediction

Supports:
- Linear regression
- Polynomial regression
- Ridge/Lasso regression
- Random Forest
- Gradient Boosting
- Support Vector Regression
- Neural Networks

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import logging
import pickle
import json
from enum import Enum
from typing import Optional, Dict, List, Any, Tuple
from pathlib import Path
from dataclasses import dataclass

import numpy as np
import pandas as pd

# Scikit-learn imports
from sklearn.linear_model import LinearRegression, Ridge, Lasso
from sklearn.preprocessing import PolynomialFeatures, StandardScaler
from sklearn.pipeline import Pipeline
from sklearn.ensemble import RandomForestRegressor, GradientBoostingRegressor
from sklearn.svm import SVR
from sklearn.neural_network import MLPRegressor
from sklearn.model_selection import cross_val_score, train_test_split
from sklearn.metrics import mean_squared_error, mean_absolute_error, r2_score

logger = logging.getLogger(__name__)


class ModelType(Enum):
    """Supported model types"""
    LINEAR = "linear"
    POLYNOMIAL = "polynomial"
    RIDGE = "ridge"
    LASSO = "lasso"
    RANDOM_FOREST = "random_forest"
    GRADIENT_BOOSTING = "gradient_boosting"
    SVR = "svr"
    NEURAL_NETWORK = "neural_network"


@dataclass
class ModelMetrics:
    """Model performance metrics"""
    mse: float
    rmse: float
    mae: float
    r2: float
    cv_scores: Optional[List[float]] = None

    def to_dict(self) -> Dict[str, Any]:
        """Convert to dictionary"""
        return {
            'mse': self.mse,
            'rmse': self.rmse,
            'mae': self.mae,
            'r2': self.r2,
            'cv_mean': np.mean(self.cv_scores) if self.cv_scores else None,
            'cv_std': np.std(self.cv_scores) if self.cv_scores else None
        }


class ModelTrainer:
    """
    Train power/performance models

    Examples:
        # Linear model
        trainer = ModelTrainer(ModelType.LINEAR)
        trainer.train(X_train, y_train)
        y_pred = trainer.predict(X_test)

        # Polynomial model
        trainer = ModelTrainer(
            ModelType.POLYNOMIAL,
            options={'degree': 3}
        )
        trainer.train(X_train, y_train)

        # Random Forest
        trainer = ModelTrainer(
            ModelType.RANDOM_FOREST,
            options={
                'n_estimators': 100,
                'max_depth': 10
            }
        )
    """

    def __init__(
        self,
        model_type: ModelType,
        options: Optional[Dict[str, Any]] = None
    ):
        """
        Initialize model trainer

        Args:
            model_type: Type of model to train
            options: Model-specific options
        """
        self.model_type = model_type
        self.options = options or {}
        self.model = None
        self.scaler = StandardScaler()
        self.feature_names = None
        self.target_name = None

        self._create_model()

    def _create_model(self):
        """Create the sklearn model based on type"""
        if self.model_type == ModelType.LINEAR:
            self.model = LinearRegression()

        elif self.model_type == ModelType.POLYNOMIAL:
            degree = self.options.get('degree', 2)
            self.model = Pipeline([
                ('poly', PolynomialFeatures(degree=degree)),
                ('linear', LinearRegression())
            ])

        elif self.model_type == ModelType.RIDGE:
            alpha = self.options.get('alpha', 1.0)
            self.model = Ridge(alpha=alpha)

        elif self.model_type == ModelType.LASSO:
            alpha = self.options.get('alpha', 1.0)
            self.model = Lasso(alpha=alpha)

        elif self.model_type == ModelType.RANDOM_FOREST:
            n_estimators = self.options.get('n_estimators', 100)
            max_depth = self.options.get('max_depth', None)
            self.model = RandomForestRegressor(
                n_estimators=n_estimators,
                max_depth=max_depth,
                random_state=42,
                n_jobs=-1
            )

        elif self.model_type == ModelType.GRADIENT_BOOSTING:
            n_estimators = self.options.get('n_estimators', 100)
            learning_rate = self.options.get('learning_rate', 0.1)
            max_depth = self.options.get('max_depth', 3)
            self.model = GradientBoostingRegressor(
                n_estimators=n_estimators,
                learning_rate=learning_rate,
                max_depth=max_depth,
                random_state=42
            )

        elif self.model_type == ModelType.SVR:
            kernel = self.options.get('kernel', 'rbf')
            C = self.options.get('C', 1.0)
            self.model = SVR(kernel=kernel, C=C)

        elif self.model_type == ModelType.NEURAL_NETWORK:
            hidden_layers = self.options.get('layers', [100, 50])
            activation = self.options.get('activation', 'relu')
            learning_rate = self.options.get('learning_rate', 0.001)

            self.model = MLPRegressor(
                hidden_layer_sizes=tuple(hidden_layers),
                activation=activation,
                learning_rate_init=learning_rate,
                random_state=42,
                max_iter=1000
            )
        else:
            raise ValueError(f"Unsupported model type: {self.model_type}")

    def train(
        self,
        X: np.ndarray,
        y: np.ndarray,
        feature_names: Optional[List[str]] = None,
        target_name: Optional[str] = None,
        scale_features: bool = True,
        cross_validate: bool = True,
        cv_folds: int = 5
    ) -> ModelMetrics:
        """
        Train the model

        Args:
            X: Feature matrix (n_samples, n_features)
            y: Target vector (n_samples,)
            feature_names: Names of features
            target_name: Name of target variable
            scale_features: Whether to scale features
            cross_validate: Whether to perform cross-validation
            cv_folds: Number of CV folds

        Returns:
            Model performance metrics
        """
        logger.info(f"Training {self.model_type.value} model")
        logger.info(f"Training data: {X.shape[0]} samples, {X.shape[1]} features")

        self.feature_names = feature_names
        self.target_name = target_name

        # Scale features if requested
        if scale_features:
            X = self.scaler.fit_transform(X)

        # Train the model
        self.model.fit(X, y)

        # Make predictions on training data
        y_pred = self.model.predict(X)

        # Calculate metrics
        mse = mean_squared_error(y, y_pred)
        rmse = np.sqrt(mse)
        mae = mean_absolute_error(y, y_pred)
        r2 = r2_score(y, y_pred)

        logger.info(f"Training MSE: {mse:.4f}")
        logger.info(f"Training RMSE: {rmse:.4f}")
        logger.info(f"Training MAE: {mae:.4f}")
        logger.info(f"Training R²: {r2:.4f}")

        # Cross-validation
        cv_scores = None
        if cross_validate:
            cv_scores = cross_val_score(
                self.model,
                X,
                y,
                cv=cv_folds,
                scoring='r2'
            )
            logger.info(f"CV R² scores: {cv_scores}")
            logger.info(f"CV R² mean: {np.mean(cv_scores):.4f} (+/- {np.std(cv_scores):.4f})")

        return ModelMetrics(
            mse=mse,
            rmse=rmse,
            mae=mae,
            r2=r2,
            cv_scores=cv_scores.tolist() if cv_scores is not None else None
        )

    def predict(
        self,
        X: np.ndarray,
        scale_features: bool = True
    ) -> np.ndarray:
        """
        Make predictions

        Args:
            X: Feature matrix
            scale_features: Whether to scale features

        Returns:
            Predictions
        """
        if self.model is None:
            raise RuntimeError("Model not trained yet")

        if scale_features:
            X = self.scaler.transform(X)

        return self.model.predict(X)

    def evaluate(
        self,
        X: np.ndarray,
        y: np.ndarray,
        scale_features: bool = True
    ) -> ModelMetrics:
        """
        Evaluate model on test data

        Args:
            X: Test features
            y: Test targets
            scale_features: Whether to scale features

        Returns:
            Model metrics
        """
        y_pred = self.predict(X, scale_features=scale_features)

        mse = mean_squared_error(y, y_pred)
        rmse = np.sqrt(mse)
        mae = mean_absolute_error(y, y_pred)
        r2 = r2_score(y, y_pred)

        logger.info(f"Test MSE: {mse:.4f}")
        logger.info(f"Test RMSE: {rmse:.4f}")
        logger.info(f"Test MAE: {mae:.4f}")
        logger.info(f"Test R²: {r2:.4f}")

        return ModelMetrics(
            mse=mse,
            rmse=rmse,
            mae=mae,
            r2=r2
        )

    def get_feature_importance(self) -> Optional[Dict[str, float]]:
        """
        Get feature importance (for tree-based models)

        Returns:
            Dictionary of feature importances or None
        """
        if self.model is None:
            return None

        # Only works for tree-based models
        if hasattr(self.model, 'feature_importances_'):
            importances = self.model.feature_importances_

            if self.feature_names:
                return dict(zip(self.feature_names, importances))
            else:
                return {f'feature_{i}': imp for i, imp in enumerate(importances)}

        return None

    def save(self, path: str):
        """
        Save model to disk

        Args:
            path: Path to save model
        """
        model_data = {
            'model': self.model,
            'scaler': self.scaler,
            'model_type': self.model_type.value,
            'options': self.options,
            'feature_names': self.feature_names,
            'target_name': self.target_name
        }

        with open(path, 'wb') as f:
            pickle.dump(model_data, f)

        logger.info(f"Model saved to {path}")

    @classmethod
    def load(cls, path: str) -> 'ModelTrainer':
        """
        Load model from disk

        Args:
            path: Path to model file

        Returns:
            Loaded ModelTrainer
        """
        with open(path, 'rb') as f:
            model_data = pickle.load(f)

        # Create instance
        model_type = ModelType(model_data['model_type'])
        trainer = cls(model_type, model_data['options'])

        # Restore state
        trainer.model = model_data['model']
        trainer.scaler = model_data['scaler']
        trainer.feature_names = model_data['feature_names']
        trainer.target_name = model_data['target_name']

        logger.info(f"Model loaded from {path}")
        return trainer

    def export_metadata(self, path: str):
        """
        Export model metadata as JSON

        Args:
            path: Path to JSON file
        """
        metadata = {
            'model_type': self.model_type.value,
            'options': self.options,
            'feature_names': self.feature_names,
            'target_name': self.target_name,
            'feature_importance': self.get_feature_importance()
        }

        with open(path, 'w') as f:
            json.dump(metadata, f, indent=2)

        logger.info(f"Model metadata exported to {path}")


def compare_models(
    models: List[ModelTrainer],
    X_test: np.ndarray,
    y_test: np.ndarray,
    model_names: Optional[List[str]] = None
) -> pd.DataFrame:
    """
    Compare multiple models on test data

    Args:
        models: List of trained models
        X_test: Test features
        y_test: Test targets
        model_names: Optional names for models

    Returns:
        DataFrame with comparison results
    """
    if model_names is None:
        model_names = [f"Model {i+1}" for i in range(len(models))]

    results = []

    for model, name in zip(models, model_names):
        metrics = model.evaluate(X_test, y_test)
        results.append({
            'Model': name,
            'Type': model.model_type.value,
            'MSE': metrics.mse,
            'RMSE': metrics.rmse,
            'MAE': metrics.mae,
            'R²': metrics.r2
        })

    df = pd.DataFrame(results)
    df = df.sort_values('R²', ascending=False)

    logger.info("\nModel Comparison:")
    logger.info(f"\n{df.to_string()}")

    return df


if __name__ == '__main__':
    """Example usage"""
    logging.basicConfig(
        level=logging.INFO,
        format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
    )

    # Generate synthetic data
    np.random.seed(42)
    n_samples = 1000

    # Features: frequency, num_cores, power_cap
    X = np.random.randn(n_samples, 3)

    # Target: execution time (with non-linear relationship)
    y = 100 + 10 * X[:, 0] - 5 * X[:, 1] + 3 * X[:, 2]**2 + np.random.randn(n_samples) * 2

    # Split data
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.2, random_state=42
    )

    # Train different models
    models = []

    print("Training Linear Model...")
    linear = ModelTrainer(ModelType.LINEAR)
    linear.train(X_train, y_train, feature_names=['freq', 'cores', 'power'])
    models.append(('Linear', linear))

    print("\nTraining Polynomial Model...")
    poly = ModelTrainer(ModelType.POLYNOMIAL, {'degree': 2})
    poly.train(X_train, y_train)
    models.append(('Polynomial', poly))

    print("\nTraining Random Forest...")
    rf = ModelTrainer(ModelType.RANDOM_FOREST, {'n_estimators': 50})
    rf.train(X_train, y_train)
    models.append(('Random Forest', rf))

    # Compare models
    print("\n" + "="*60)
    print("Model Comparison on Test Data")
    print("="*60)
    comparison = compare_models(
        [m[1] for m in models],
        X_test,
        y_test,
        [m[0] for m in models]
    )
