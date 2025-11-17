#!/usr/bin/env python3
"""
CPU Frequency Control (DVFS)

Provides interface to control CPU frequency on Linux systems via cpufreq.

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import logging
import os
import subprocess
from typing import List, Optional, Tuple
from pathlib import Path
from enum import Enum

logger = logging.getLogger(__name__)


class FrequencyUnit(Enum):
    """Frequency units"""
    HZ = 1
    KHZ = 1000
    MHZ = 1000000
    GHZ = 1000000000


class FrequencyControl:
    """
    Control CPU frequency using cpufreq interface

    Requires root/sudo access for write operations.

    Examples:
        # Get current frequency
        freq_ctrl = FrequencyControl()
        freq = freq_ctrl.get_current_frequency(cpu=0)
        print(f"CPU 0 frequency: {freq} MHz")

        # Set frequency
        freq_ctrl.set_frequency(cpu=0, freq=2400, unit=FrequencyUnit.MHZ)

        # Set frequency for all CPUs
        freq_ctrl.set_frequency_all(freq=2000, unit=FrequencyUnit.MHZ)

        # Get available frequencies
        freqs = freq_ctrl.get_available_frequencies(cpu=0)
        print(f"Available: {freqs}")
    """

    CPUFREQ_PATH = "/sys/devices/system/cpu"

    def __init__(self):
        """Initialize frequency control"""
        self._check_cpufreq_support()

    def _check_cpufreq_support(self):
        """Check if cpufreq is supported"""
        if not Path(self.CPUFREQ_PATH).exists():
            raise RuntimeError(
                "cpufreq not supported on this system. "
                f"Path does not exist: {self.CPUFREQ_PATH}"
            )

    def _get_cpu_path(self, cpu: int) -> Path:
        """Get cpufreq path for a CPU"""
        return Path(self.CPUFREQ_PATH) / f"cpu{cpu}" / "cpufreq"

    def _read_sysfs(self, cpu: int, filename: str) -> str:
        """Read cpufreq sysfs file"""
        path = self._get_cpu_path(cpu) / filename

        try:
            with open(path, 'r') as f:
                return f.read().strip()
        except FileNotFoundError:
            raise RuntimeError(f"CPU {cpu} or file {filename} not found")
        except PermissionError:
            raise PermissionError(f"Permission denied reading {path}")

    def _write_sysfs(self, cpu: int, filename: str, value: str):
        """Write to cpufreq sysfs file (requires root)"""
        path = self._get_cpu_path(cpu) / filename

        try:
            with open(path, 'w') as f:
                f.write(str(value))
        except PermissionError:
            raise PermissionError(
                f"Permission denied writing to {path}. "
                "Frequency control requires root/sudo access."
            )

    def get_num_cpus(self) -> int:
        """Get number of CPUs"""
        try:
            result = subprocess.run(
                ['nproc'],
                capture_output=True,
                text=True,
                check=True
            )
            return int(result.stdout.strip())
        except:
            # Fallback: count cpu* directories
            cpu_dirs = list(Path(self.CPUFREQ_PATH).glob("cpu[0-9]*"))
            return len(cpu_dirs)

    def get_current_frequency(
        self,
        cpu: int = 0,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ) -> float:
        """
        Get current frequency for a CPU

        Args:
            cpu: CPU number
            unit: Unit for frequency

        Returns:
            Current frequency in specified unit
        """
        # Read frequency in kHz
        freq_khz = int(self._read_sysfs(cpu, 'scaling_cur_freq'))

        # Convert to requested unit
        freq = freq_khz * FrequencyUnit.KHZ.value / unit.value
        return freq

    def get_min_frequency(
        self,
        cpu: int = 0,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ) -> float:
        """Get minimum frequency for a CPU"""
        freq_khz = int(self._read_sysfs(cpu, 'cpuinfo_min_freq'))
        freq = freq_khz * FrequencyUnit.KHZ.value / unit.value
        return freq

    def get_max_frequency(
        self,
        cpu: int = 0,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ) -> float:
        """Get maximum frequency for a CPU"""
        freq_khz = int(self._read_sysfs(cpu, 'cpuinfo_max_freq'))
        freq = freq_khz * FrequencyUnit.KHZ.value / unit.value
        return freq

    def get_available_frequencies(
        self,
        cpu: int = 0,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ) -> List[float]:
        """
        Get list of available frequencies

        Args:
            cpu: CPU number
            unit: Unit for frequencies

        Returns:
            List of available frequencies
        """
        try:
            # Try discrete frequencies first
            freq_str = self._read_sysfs(cpu, 'scaling_available_frequencies')
            freqs_khz = [int(f) for f in freq_str.split()]
        except:
            # If not available, return min/max range
            min_freq = self.get_min_frequency(cpu, FrequencyUnit.KHZ)
            max_freq = self.get_max_frequency(cpu, FrequencyUnit.KHZ)
            freqs_khz = [min_freq, max_freq]

        # Convert to requested unit
        freqs = [f * FrequencyUnit.KHZ.value / unit.value for f in freqs_khz]
        return sorted(freqs)

    def set_frequency(
        self,
        cpu: int,
        freq: float,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ):
        """
        Set CPU frequency

        Args:
            cpu: CPU number
            freq: Target frequency
            unit: Unit for frequency

        Raises:
            PermissionError: If not run as root
            ValueError: If frequency out of range
        """
        # Convert to kHz
        freq_khz = int(freq * unit.value / FrequencyUnit.KHZ.value)

        # Validate frequency range
        min_freq_khz = int(self.get_min_frequency(cpu, FrequencyUnit.KHZ))
        max_freq_khz = int(self.get_max_frequency(cpu, FrequencyUnit.KHZ))

        if freq_khz < min_freq_khz or freq_khz > max_freq_khz:
            raise ValueError(
                f"Frequency {freq} {unit.name} out of range "
                f"[{min_freq_khz} kHz, {max_freq_khz} kHz]"
            )

        # Set min and max to the same value to lock frequency
        self._write_sysfs(cpu, 'scaling_min_freq', str(freq_khz))
        self._write_sysfs(cpu, 'scaling_max_freq', str(freq_khz))

        logger.info(f"Set CPU {cpu} frequency to {freq} {unit.name}")

    def set_frequency_all(
        self,
        freq: float,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ):
        """
        Set frequency for all CPUs

        Args:
            freq: Target frequency
            unit: Unit for frequency
        """
        num_cpus = self.get_num_cpus()

        for cpu in range(num_cpus):
            try:
                self.set_frequency(cpu, freq, unit)
            except Exception as e:
                logger.warning(f"Failed to set frequency for CPU {cpu}: {e}")

        logger.info(f"Set frequency to {freq} {unit.name} for {num_cpus} CPUs")

    def set_frequency_range(
        self,
        cpu: int,
        min_freq: float,
        max_freq: float,
        unit: FrequencyUnit = FrequencyUnit.MHZ
    ):
        """
        Set frequency range (allows governor to vary frequency)

        Args:
            cpu: CPU number
            min_freq: Minimum frequency
            max_freq: Maximum frequency
            unit: Unit for frequencies
        """
        min_freq_khz = int(min_freq * unit.value / FrequencyUnit.KHZ.value)
        max_freq_khz = int(max_freq * unit.value / FrequencyUnit.KHZ.value)

        self._write_sysfs(cpu, 'scaling_min_freq', str(min_freq_khz))
        self._write_sysfs(cpu, 'scaling_max_freq', str(max_freq_khz))

        logger.info(
            f"Set CPU {cpu} frequency range to "
            f"[{min_freq}, {max_freq}] {unit.name}"
        )

    def get_scaling_info(self, cpu: int = 0) -> dict:
        """
        Get scaling information for a CPU

        Args:
            cpu: CPU number

        Returns:
            Dictionary with scaling info
        """
        info = {
            'cpu': cpu,
            'current_freq_mhz': self.get_current_frequency(cpu),
            'min_freq_mhz': self.get_min_frequency(cpu),
            'max_freq_mhz': self.get_max_frequency(cpu),
            'available_frequencies': self.get_available_frequencies(cpu),
            'scaling_driver': self._read_sysfs(cpu, 'scaling_driver'),
            'scaling_governor': self._read_sysfs(cpu, 'scaling_governor'),
        }

        try:
            info['scaling_min_freq'] = int(self._read_sysfs(cpu, 'scaling_min_freq')) / 1000
            info['scaling_max_freq'] = int(self._read_sysfs(cpu, 'scaling_max_freq')) / 1000
        except:
            pass

        return info

    def print_info(self, cpu: int = 0):
        """Print scaling information"""
        info = self.get_scaling_info(cpu)

        print(f"\nCPU {cpu} Frequency Information:")
        print(f"  Current Frequency: {info['current_freq_mhz']:.0f} MHz")
        print(f"  Min Frequency:     {info['min_freq_mhz']:.0f} MHz")
        print(f"  Max Frequency:     {info['max_freq_mhz']:.0f} MHz")
        print(f"  Scaling Driver:    {info['scaling_driver']}")
        print(f"  Scaling Governor:  {info['scaling_governor']}")

        if 'scaling_min_freq' in info:
            print(f"  Scaling Min:       {info['scaling_min_freq']:.0f} MHz")
            print(f"  Scaling Max:       {info['scaling_max_freq']:.0f} MHz")

        print(f"  Available Frequencies:")
        for freq in info['available_frequencies'][:10]:  # Show first 10
            print(f"    {freq:.0f} MHz")

        if len(info['available_frequencies']) > 10:
            print(f"    ... and {len(info['available_frequencies']) - 10} more")


if __name__ == '__main__':
    """Example usage"""
    logging.basicConfig(
        level=logging.INFO,
        format='%(asctime)s - %(levelname)s - %(message)s'
    )

    try:
        freq_ctrl = FrequencyControl()

        print("\n" + "="*60)
        print("CPU Frequency Control Example")
        print("="*60)

        # Show info for CPU 0
        freq_ctrl.print_info(cpu=0)

        # Get current frequency for all CPUs
        num_cpus = freq_ctrl.get_num_cpus()
        print(f"\nSystem has {num_cpus} CPUs")

        print("\nCurrent frequencies:")
        for cpu in range(min(4, num_cpus)):  # Show first 4
            freq = freq_ctrl.get_current_frequency(cpu)
            print(f"  CPU {cpu}: {freq:.0f} MHz")

        # Example: Set frequency (requires root)
        # Uncomment to actually set frequency:
        # print("\nSetting CPU 0 to 2.4 GHz...")
        # freq_ctrl.set_frequency(0, 2.4, FrequencyUnit.GHZ)
        # print(f"New frequency: {freq_ctrl.get_current_frequency(0):.0f} MHz")

    except PermissionError as e:
        print(f"\nPermission Error: {e}")
        print("Note: Frequency control requires root/sudo access")
    except Exception as e:
        print(f"\nError: {e}")
