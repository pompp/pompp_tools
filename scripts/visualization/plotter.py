#!/usr/bin/env python3
"""
Power/Performance visualization tools

Supports:
- Line plots (power/performance over time)
- Scatter plots (power vs performance)
- Bar charts (comparisons)
- Heatmaps (multi-dimensional data)
- Pareto frontiers
- Histograms

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import logging
from enum import Enum
from typing import Optional, List, Tuple, Dict, Any
from pathlib import Path

import numpy as np
import matplotlib.pyplot as plt
import matplotlib.colors as mcolors
from matplotlib.figure import Figure
from matplotlib.axes import Axes
import seaborn as sns

logger = logging.getLogger(__name__)

# Set style
sns.set_style("whitegrid")
plt.rcParams['figure.figsize'] = (10, 6)
plt.rcParams['font.size'] = 10


class PlotType(Enum):
    """Supported plot types"""
    LINE = "line"
    SCATTER = "scatter"
    BAR = "bar"
    HISTOGRAM = "histogram"
    HEATMAP = "heatmap"
    CONTOUR = "contour"
    PARETO = "pareto"


class Plotter:
    """
    Create power/performance visualizations

    Examples:
        # Line plot
        plotter = Plotter()
        plotter.plot_line(
            x=time_data,
            y=power_data,
            title='Power Over Time',
            xlabel='Time (s)',
            ylabel='Power (W)'
        )
        plotter.save('power_timeline.png')

        # Scatter plot
        plotter.plot_scatter(
            x=power_data,
            y=performance_data,
            title='Performance vs Power',
            xlabel='Power (W)',
            ylabel='GFLOPS'
        )

        # Pareto frontier
        plotter.plot_pareto(
            power=power_configs,
            performance=perf_configs,
            config_names=config_labels
        )
    """

    def __init__(self, figsize: Tuple[int, int] = (10, 6)):
        """
        Initialize plotter

        Args:
            figsize: Figure size (width, height)
        """
        self.fig: Optional[Figure] = None
        self.ax: Optional[Axes] = None
        self.figsize = figsize

    def _create_figure(self):
        """Create new figure and axes"""
        self.fig, self.ax = plt.subplots(figsize=self.figsize)

    def plot_line(
        self,
        x: np.ndarray,
        y: np.ndarray,
        title: str = '',
        xlabel: str = '',
        ylabel: str = '',
        label: Optional[str] = None,
        color: Optional[str] = None,
        linestyle: str = '-',
        marker: Optional[str] = None,
        grid: bool = True
    ):
        """
        Create line plot

        Args:
            x: X-axis data
            y: Y-axis data
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            label: Line label (for legend)
            color: Line color
            linestyle: Line style ('-', '--', '-.', ':')
            marker: Marker style ('o', 's', '^', etc.)
            grid: Show grid
        """
        if self.fig is None:
            self._create_figure()

        self.ax.plot(
            x, y,
            label=label,
            color=color,
            linestyle=linestyle,
            marker=marker,
            linewidth=2,
            markersize=6
        )

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)
        if label:
            self.ax.legend()
        if grid:
            self.ax.grid(True, alpha=0.3)

        return self

    def plot_scatter(
        self,
        x: np.ndarray,
        y: np.ndarray,
        title: str = '',
        xlabel: str = '',
        ylabel: str = '',
        label: Optional[str] = None,
        color: Optional[str] = None,
        marker: str = 'o',
        size: float = 50,
        alpha: float = 0.6,
        colorbar: bool = False,
        c: Optional[np.ndarray] = None
    ):
        """
        Create scatter plot

        Args:
            x: X-axis data
            y: Y-axis data
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            label: Data label
            color: Marker color
            marker: Marker style
            size: Marker size
            alpha: Transparency
            colorbar: Show colorbar
            c: Color values (for gradient)
        """
        if self.fig is None:
            self._create_figure()

        scatter = self.ax.scatter(
            x, y,
            label=label,
            color=color,
            marker=marker,
            s=size,
            alpha=alpha,
            c=c,
            cmap='viridis' if c is not None else None
        )

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)
        if label:
            self.ax.legend()

        if colorbar and c is not None:
            plt.colorbar(scatter, ax=self.ax)

        return self

    def plot_bar(
        self,
        categories: List[str],
        values: np.ndarray,
        title: str = '',
        xlabel: str = '',
        ylabel: str = '',
        color: Optional[str] = None,
        horizontal: bool = False
    ):
        """
        Create bar chart

        Args:
            categories: Category labels
            values: Bar heights/lengths
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            color: Bar color
            horizontal: Horizontal bars
        """
        if self.fig is None:
            self._create_figure()

        x = np.arange(len(categories))

        if horizontal:
            self.ax.barh(x, values, color=color, alpha=0.7)
            self.ax.set_yticks(x)
            self.ax.set_yticklabels(categories)
        else:
            self.ax.bar(x, values, color=color, alpha=0.7)
            self.ax.set_xticks(x)
            self.ax.set_xticklabels(categories, rotation=45, ha='right')

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)

        plt.tight_layout()
        return self

    def plot_histogram(
        self,
        data: np.ndarray,
        bins: int = 30,
        title: str = '',
        xlabel: str = '',
        ylabel: str = 'Frequency',
        color: Optional[str] = None,
        density: bool = False
    ):
        """
        Create histogram

        Args:
            data: Data to histogram
            bins: Number of bins
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            color: Bar color
            density: Normalize to probability density
        """
        if self.fig is None:
            self._create_figure()

        self.ax.hist(
            data,
            bins=bins,
            color=color or 'steelblue',
            alpha=0.7,
            density=density,
            edgecolor='black'
        )

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)

        return self

    def plot_heatmap(
        self,
        data: np.ndarray,
        title: str = '',
        xlabel: str = '',
        ylabel: str = '',
        xticklabels: Optional[List[str]] = None,
        yticklabels: Optional[List[str]] = None,
        cmap: str = 'viridis',
        annotate: bool = True,
        fmt: str = '.2f',
        cbar_label: str = ''
    ):
        """
        Create heatmap

        Args:
            data: 2D array to visualize
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            xticklabels: X-axis tick labels
            yticklabels: Y-axis tick labels
            cmap: Colormap
            annotate: Annotate cells with values
            fmt: Annotation format
            cbar_label: Colorbar label
        """
        if self.fig is None:
            self._create_figure()

        im = self.ax.imshow(data, cmap=cmap, aspect='auto')

        # Set ticks
        if xticklabels:
            self.ax.set_xticks(np.arange(len(xticklabels)))
            self.ax.set_xticklabels(xticklabels, rotation=45, ha='right')
        if yticklabels:
            self.ax.set_yticks(np.arange(len(yticklabels)))
            self.ax.set_yticklabels(yticklabels)

        # Colorbar
        cbar = plt.colorbar(im, ax=self.ax)
        if cbar_label:
            cbar.set_label(cbar_label, fontsize=12)

        # Annotate
        if annotate:
            for i in range(data.shape[0]):
                for j in range(data.shape[1]):
                    text = self.ax.text(
                        j, i, format(data[i, j], fmt),
                        ha="center", va="center", color="white"
                    )

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)

        plt.tight_layout()
        return self

    def plot_pareto(
        self,
        power: np.ndarray,
        performance: np.ndarray,
        labels: Optional[List[str]] = None,
        title: str = 'Pareto Frontier: Performance vs Power',
        xlabel: str = 'Power (W)',
        ylabel: str = 'Performance',
        show_frontier: bool = True,
        annotate_points: bool = True
    ):
        """
        Plot Pareto frontier

        Args:
            power: Power consumption values
            performance: Performance values
            labels: Point labels
            title: Plot title
            xlabel: X-axis label
            ylabel: Y-axis label
            show_frontier: Draw Pareto frontier line
            annotate_points: Annotate points with labels
        """
        if self.fig is None:
            self._create_figure()

        # Find Pareto frontier points
        pareto_indices = self._find_pareto_frontier(power, performance)

        # Plot all points
        self.ax.scatter(
            power, performance,
            c='lightblue',
            s=100,
            alpha=0.5,
            label='All configurations'
        )

        # Highlight Pareto points
        self.ax.scatter(
            power[pareto_indices],
            performance[pareto_indices],
            c='red',
            s=150,
            marker='*',
            label='Pareto optimal',
            zorder=10
        )

        # Draw Pareto frontier
        if show_frontier:
            sorted_indices = pareto_indices[np.argsort(power[pareto_indices])]
            self.ax.plot(
                power[sorted_indices],
                performance[sorted_indices],
                'r--',
                linewidth=2,
                alpha=0.7,
                label='Pareto frontier'
            )

        # Annotate points
        if annotate_points and labels:
            for i in pareto_indices:
                self.ax.annotate(
                    labels[i] if i < len(labels) else f'Config {i}',
                    (power[i], performance[i]),
                    xytext=(10, 10),
                    textcoords='offset points',
                    fontsize=9,
                    bbox=dict(boxstyle='round,pad=0.3', facecolor='yellow', alpha=0.5)
                )

        if title:
            self.ax.set_title(title, fontsize=14, fontweight='bold')
        if xlabel:
            self.ax.set_xlabel(xlabel, fontsize=12)
        if ylabel:
            self.ax.set_ylabel(ylabel, fontsize=12)

        self.ax.legend()
        return self

    @staticmethod
    def _find_pareto_frontier(
        power: np.ndarray,
        performance: np.ndarray
    ) -> np.ndarray:
        """
        Find Pareto frontier points (minimize power, maximize performance)

        Args:
            power: Power values (to minimize)
            performance: Performance values (to maximize)

        Returns:
            Indices of Pareto optimal points
        """
        n_points = len(power)
        is_pareto = np.ones(n_points, dtype=bool)

        for i in range(n_points):
            for j in range(n_points):
                if i != j:
                    # Point j dominates point i if:
                    # - j has lower or equal power AND higher performance
                    # OR
                    # - j has lower power AND equal or higher performance
                    if ((power[j] <= power[i] and performance[j] > performance[i]) or
                        (power[j] < power[i] and performance[j] >= performance[i])):
                        is_pareto[i] = False
                        break

        return np.where(is_pareto)[0]

    def save(
        self,
        filename: str,
        dpi: int = 300,
        transparent: bool = False
    ):
        """
        Save figure to file

        Args:
            filename: Output filename
            dpi: Resolution
            transparent: Transparent background
        """
        if self.fig is None:
            logger.error("No figure to save")
            return

        plt.tight_layout()
        self.fig.savefig(
            filename,
            dpi=dpi,
            transparent=transparent,
            bbox_inches='tight'
        )
        logger.info(f"Plot saved to {filename}")

    def show(self):
        """Display the plot"""
        if self.fig is None:
            logger.error("No figure to show")
            return

        plt.tight_layout()
        plt.show()

    def close(self):
        """Close the figure"""
        if self.fig is not None:
            plt.close(self.fig)
            self.fig = None
            self.ax = None


if __name__ == '__main__':
    """Example usage"""
    logging.basicConfig(level=logging.INFO)

    # Generate example data
    np.random.seed(42)

    # Example 1: Line plot
    print("Creating line plot...")
    time = np.linspace(0, 100, 100)
    power = 150 + 20 * np.sin(0.1 * time) + np.random.randn(100) * 5

    plotter = Plotter()
    plotter.plot_line(
        time, power,
        title='Power Consumption Over Time',
        xlabel='Time (s)',
        ylabel='Power (W)',
        color='steelblue'
    )
    plotter.save('/tmp/power_timeline.png')
    plotter.close()

    # Example 2: Scatter plot
    print("Creating scatter plot...")
    power_configs = np.random.uniform(100, 200, 50)
    perf_configs = 1000 - 5 * power_configs + np.random.randn(50) * 30

    plotter = Plotter()
    plotter.plot_scatter(
        power_configs, perf_configs,
        title='Performance vs Power',
        xlabel='Power (W)',
        ylabel='Performance (GFLOPS)',
        color='darkgreen'
    )
    plotter.save('/tmp/perf_vs_power.png')
    plotter.close()

    # Example 3: Pareto frontier
    print("Creating Pareto frontier...")
    labels = [f'Config{i}' for i in range(len(power_configs))]

    plotter = Plotter()
    plotter.plot_pareto(
        power_configs, perf_configs,
        labels=labels
    )
    plotter.save('/tmp/pareto_frontier.png')
    plotter.close()

    print("All plots saved to /tmp/")
