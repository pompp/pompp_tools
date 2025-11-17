#!/usr/bin/env python3
"""
RAPL Power Capping Control

Interface to control Intel/AMD RAPL power limits via MSRs or PowerCap sysfs.

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import logging
import os
import struct
from typing import Optional, Dict, List
from pathlib import Path
from enum import Enum
from dataclasses import dataclass

logger = logging.getLogger(__name__)


class PowerDomain(Enum):
    """RAPL power domains"""
    PACKAGE = "package"       # PKG domain
    CORE = "core"            # PP0 domain
    UNCORE = "uncore"        # PP1 domain (graphics)
    DRAM = "dram"            # DRAM domain
    PLATFORM = "psys"        # Platform domain (Skylake+)


@dataclass
class PowerLimit:
    """RAPL power limit configuration"""
    power_limit_watts: float
    time_window_seconds: float
    enabled: bool


class RAPLControl:
    """
    Control RAPL power limits

    Uses Linux PowerCap interface (/sys/class/powercap/intel-rapl)

    Requires root access for power limit modifications.

    Examples:
        # Get current power limit
        rapl = RAPLControl()
        limit = rapl.get_power_limit(PowerDomain.PACKAGE, socket=0)
        print(f"Package power limit: {limit.power_limit_watts}W")

        # Set power limit
        rapl.set_power_limit(
            PowerDomain.PACKAGE,
            socket=0,
            power_watts=150.0,
            time_window_seconds=1.0
        )

        # Get current power consumption
        power = rapl.get_current_power(PowerDomain.PACKAGE, socket=0)
        print(f"Current power: {power:.2f}W")
    """

    POWERCAP_PATH = "/sys/class/powercap/intel-rapl"

    def __init__(self):
        """Initialize RAPL control"""
        self._check_rapl_support()
        self._discover_domains()

    def _check_rapl_support(self):
        """Check if RAPL PowerCap interface is available"""
        if not Path(self.POWERCAP_PATH).exists():
            raise RuntimeError(
                "RAPL PowerCap not supported on this system. "
                f"Path does not exist: {self.POWERCAP_PATH}\n"
                "Make sure intel_rapl or intel_rapl_msr kernel module is loaded."
            )

    def _discover_domains(self):
        """Discover available RAPL domains"""
        self.domains = {}

        # Find all intel-rapl:N directories
        rapl_dirs = sorted(Path(self.POWERCAP_PATH).glob("intel-rapl:*"))

        for rapl_dir in rapl_dirs:
            # Skip subdomain directories (intel-rapl:N:M)
            if rapl_dir.name.count(':') > 1:
                continue

            try:
                name_file = rapl_dir / "name"
                with open(name_file, 'r') as f:
                    name = f.read().strip()

                self.domains[rapl_dir.name] = {
                    'path': rapl_dir,
                    'name': name,
                    'subdomains': {}
                }

                # Find subdomains
                subdomain_dirs = sorted(rapl_dir.glob("intel-rapl:*:*"))
                for subdomain_dir in subdomain_dirs:
                    try:
                        subname_file = subdomain_dir / "name"
                        with open(subname_file, 'r') as f:
                            subname = f.read().strip()

                        self.domains[rapl_dir.name]['subdomains'][subdomain_dir.name] = {
                            'path': subdomain_dir,
                            'name': subname
                        }
                    except:
                        pass

            except Exception as e:
                logger.warning(f"Failed to read {rapl_dir}: {e}")

    def _find_domain_path(
        self,
        domain: PowerDomain,
        socket: int = 0
    ) -> Optional[Path]:
        """Find PowerCap path for a domain"""
        domain_names = {
            PowerDomain.PACKAGE: 'package',
            PowerDomain.CORE: 'core',
            PowerDomain.UNCORE: 'uncore',
            PowerDomain.DRAM: 'dram',
            PowerDomain.PLATFORM: 'psys'
        }

        target_name = domain_names.get(domain, '').lower()

        # Search domains for matching name and socket
        socket_count = 0
        for domain_id, domain_info in sorted(self.domains.items()):
            domain_name = domain_info['name'].lower()

            if target_name in domain_name or domain_name in target_name:
                if socket_count == socket:
                    return domain_info['path']
                socket_count += 1

            # Check subdomains
            for subdomain_id, subdomain_info in domain_info['subdomains'].items():
                subdomain_name = subdomain_info['name'].lower()
                if target_name in subdomain_name or subdomain_name in target_name:
                    if socket_count == socket:
                        return subdomain_info['path']
                    socket_count += 1

        return None

    def _read_sysfs(self, path: Path, filename: str) -> str:
        """Read PowerCap sysfs file"""
        file_path = path / filename

        try:
            with open(file_path, 'r') as f:
                return f.read().strip()
        except FileNotFoundError:
            raise RuntimeError(f"File not found: {file_path}")
        except PermissionError:
            raise PermissionError(f"Permission denied reading {file_path}")

    def _write_sysfs(self, path: Path, filename: str, value: str):
        """Write to PowerCap sysfs file (requires root)"""
        file_path = path / filename

        try:
            with open(file_path, 'w') as f:
                f.write(str(value))
        except PermissionError:
            raise PermissionError(
                f"Permission denied writing to {file_path}. "
                "RAPL control requires root/sudo access."
            )

    def get_num_sockets(self) -> int:
        """Get number of CPU sockets"""
        # Count package-level domains
        count = 0
        for domain_info in self.domains.values():
            if 'package' in domain_info['name'].lower():
                count += 1
        return max(1, count)

    def get_current_power(
        self,
        domain: PowerDomain,
        socket: int = 0
    ) -> float:
        """
        Get current power consumption

        Args:
            domain: Power domain
            socket: Socket number

        Returns:
            Current power in Watts
        """
        domain_path = self._find_domain_path(domain, socket)
        if domain_path is None:
            raise ValueError(f"Domain {domain.value} not found for socket {socket}")

        try:
            # Read energy counter (microjoules)
            energy_uj = int(self._read_sysfs(domain_path, 'energy_uj'))

            # Read update time (optional, for instantaneous power calculation)
            # For now, return 0 as we need two readings to compute power
            # In practice, you'd read energy, wait, read again, compute delta/time
            return 0.0

        except FileNotFoundError:
            # energy_uj not available, try constraint_0_power_limit_uw
            try:
                power_uw = int(self._read_sysfs(domain_path, 'constraint_0_power_limit_uw'))
                return power_uw / 1e6
            except:
                raise RuntimeError(f"Cannot read power for {domain.value}")

    def get_power_limit(
        self,
        domain: PowerDomain,
        socket: int = 0,
        constraint: int = 0
    ) -> PowerLimit:
        """
        Get power limit configuration

        Args:
            domain: Power domain
            socket: Socket number
            constraint: Constraint number (0 for long-term, 1 for short-term)

        Returns:
            PowerLimit object
        """
        domain_path = self._find_domain_path(domain, socket)
        if domain_path is None:
            raise ValueError(f"Domain {domain.value} not found for socket {socket}")

        prefix = f"constraint_{constraint}_"

        try:
            # Read power limit (microwatts)
            power_uw = int(self._read_sysfs(domain_path, f'{prefix}power_limit_uw'))
            power_watts = power_uw / 1e6

            # Read time window (microseconds)
            time_window_us = int(self._read_sysfs(domain_path, f'{prefix}time_window_us'))
            time_window_sec = time_window_us / 1e6

            # Check if enabled (not all systems expose this)
            try:
                enabled_str = self._read_sysfs(domain_path, 'enabled')
                enabled = (enabled_str == '1')
            except:
                enabled = True  # Assume enabled if file doesn't exist

            return PowerLimit(
                power_limit_watts=power_watts,
                time_window_seconds=time_window_sec,
                enabled=enabled
            )

        except Exception as e:
            raise RuntimeError(f"Failed to get power limit: {e}")

    def set_power_limit(
        self,
        domain: PowerDomain,
        socket: int,
        power_watts: float,
        time_window_seconds: float = 1.0,
        constraint: int = 0
    ):
        """
        Set power limit

        Args:
            domain: Power domain
            socket: Socket number
            power_watts: Power limit in Watts
            time_window_seconds: Time window in seconds
            constraint: Constraint number (0 for long-term, 1 for short-term)

        Raises:
            PermissionError: If not run as root
            ValueError: If domain not found
        """
        domain_path = self._find_domain_path(domain, socket)
        if domain_path is None:
            raise ValueError(f"Domain {domain.value} not found for socket {socket}")

        prefix = f"constraint_{constraint}_"

        # Convert to microwatts and microseconds
        power_uw = int(power_watts * 1e6)
        time_window_us = int(time_window_seconds * 1e6)

        # Write power limit
        self._write_sysfs(domain_path, f'{prefix}power_limit_uw', str(power_uw))

        # Write time window (if supported)
        try:
            self._write_sysfs(domain_path, f'{prefix}time_window_us', str(time_window_us))
        except:
            logger.warning(f"Time window not writable for {domain.value}")

        # Enable (if supported)
        try:
            self._write_sysfs(domain_path, 'enabled', '1')
        except:
            pass

        logger.info(
            f"Set {domain.value} power limit (socket {socket}) to "
            f"{power_watts:.1f}W, window {time_window_seconds:.3f}s"
        )

    def get_max_power_limit(
        self,
        domain: PowerDomain,
        socket: int = 0
    ) -> float:
        """
        Get maximum allowed power limit

        Args:
            domain: Power domain
            socket: Socket number

        Returns:
            Maximum power limit in Watts
        """
        domain_path = self._find_domain_path(domain, socket)
        if domain_path is None:
            raise ValueError(f"Domain {domain.value} not found for socket {socket}")

        try:
            max_power_uw = int(self._read_sysfs(domain_path, 'constraint_0_max_power_uw'))
            return max_power_uw / 1e6
        except:
            # If max not available, try to get current as estimate
            try:
                limit = self.get_power_limit(domain, socket)
                return limit.power_limit_watts * 2  # Rough estimate
            except:
                return 0.0

    def list_domains(self) -> List[Dict]:
        """
        List all available RAPL domains

        Returns:
            List of domain information dictionaries
        """
        result = []

        for domain_id, domain_info in sorted(self.domains.items()):
            result.append({
                'id': domain_id,
                'name': domain_info['name'],
                'path': str(domain_info['path']),
                'type': 'package' if 'package' in domain_info['name'].lower() else 'other'
            })

            for subdomain_id, subdomain_info in domain_info['subdomains'].items():
                result.append({
                    'id': subdomain_id,
                    'name': subdomain_info['name'],
                    'path': str(subdomain_info['path']),
                    'type': 'subdomain'
                })

        return result

    def print_info(self, socket: int = 0):
        """Print RAPL information"""
        print(f"\nRAPL Information for Socket {socket}:")
        print("="*60)

        for domain in PowerDomain:
            try:
                limit = self.get_power_limit(domain, socket)
                max_limit = self.get_max_power_limit(domain, socket)

                print(f"\n{domain.value.upper()} Domain:")
                print(f"  Power Limit:     {limit.power_limit_watts:.1f} W")
                print(f"  Time Window:     {limit.time_window_seconds:.3f} s")
                print(f"  Enabled:         {limit.enabled}")
                print(f"  Max Power Limit: {max_limit:.1f} W")

            except Exception as e:
                print(f"\n{domain.value.upper()} Domain: Not available")


if __name__ == '__main__':
    """Example usage"""
    logging.basicConfig(
        level=logging.INFO,
        format='%(asctime)s - %(levelname)s - %(message)s'
    )

    try:
        rapl = RAPLControl()

        print("\n" + "="*60)
        print("RAPL Power Control Example")
        print("="*60)

        # List available domains
        print("\nAvailable RAPL domains:")
        for domain in rapl.list_domains():
            print(f"  {domain['id']}: {domain['name']}")

        # Show info for socket 0
        rapl.print_info(socket=0)

        # Example: Set power limit (requires root)
        # Uncomment to actually set power limit:
        # print("\nSetting package power limit to 120W...")
        # rapl.set_power_limit(PowerDomain.PACKAGE, socket=0, power_watts=120.0)
        # new_limit = rapl.get_power_limit(PowerDomain.PACKAGE, socket=0)
        # print(f"New limit: {new_limit.power_limit_watts:.1f}W")

    except PermissionError as e:
        print(f"\nPermission Error: {e}")
        print("Note: RAPL control requires root/sudo access")
    except Exception as e:
        print(f"\nError: {e}")
