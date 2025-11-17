#!/usr/bin/env python3
"""
PBS/PBS Pro scheduler adapter for PomPP Tools

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import subprocess
import re
import logging
import time
from typing import List, Optional, Dict
from datetime import datetime

from .base_scheduler import (
    SchedulerInterface,
    JobStatus,
    JobInfo
)

logger = logging.getLogger(__name__)


class PBSAdapter(SchedulerInterface):
    """
    PBS/PBS Pro workload manager adapter

    Supports PBS Pro 13.x through 23.x and OpenPBS
    """

    # Map PBS job states to our JobStatus enum
    STATUS_MAP = {
        'Q': JobStatus.PENDING,      # Queued
        'H': JobStatus.PENDING,      # Held
        'W': JobStatus.PENDING,      # Waiting
        'R': JobStatus.RUNNING,      # Running
        'E': JobStatus.RUNNING,      # Exiting (still running)
        'T': JobStatus.RUNNING,      # Transiting
        'F': JobStatus.COMPLETED,    # Finished
        'C': JobStatus.COMPLETED,    # Completed (PBS Pro)
        'X': JobStatus.FAILED,       # Execution failed
        'U': JobStatus.CANCELLED,    # User cancelled
        'S': JobStatus.CANCELLED,    # Suspended (treated as cancelled)
    }

    def __init__(self, config: Optional[Dict] = None):
        """
        Initialize PBS adapter

        Args:
            config: Optional configuration dictionary
                - qsub_cmd: Path to qsub (default: 'qsub')
                - qstat_cmd: Path to qstat (default: 'qstat')
                - qdel_cmd: Path to qdel (default: 'qdel')
                - pbsnodes_cmd: Path to pbsnodes (default: 'pbsnodes')
        """
        super().__init__(config)
        self.qsub_cmd = self.config.get('qsub_cmd', 'qsub')
        self.qstat_cmd = self.config.get('qstat_cmd', 'qstat')
        self.qdel_cmd = self.config.get('qdel_cmd', 'qdel')
        self.pbsnodes_cmd = self.config.get('pbsnodes_cmd', 'pbsnodes')

    def submit_job(self, script_path: str, **kwargs) -> str:
        """
        Submit a job to PBS using qsub

        Args:
            script_path: Path to job script
            **kwargs: Submission options
                - job_name: Job name
                - nodes: Number of nodes
                - tasks: Number of tasks/processes (ncpus)
                - time_limit: Time limit (HH:MM:SS)
                - partition: Queue name
                - depends_on: List of job IDs to depend on
                - output: Output file path
                - error: Error file path
                - env: Environment variables dict
                - account: Account to charge (project)
                - select: PBS select statement (overrides nodes/tasks)

        Returns:
            Job ID string

        Raises:
            RuntimeError: If submission fails
        """
        cmd = [self.qsub_cmd]

        # Build qsub options
        if 'job_name' in kwargs:
            cmd.extend(['-N', kwargs['job_name']])

        # PBS uses a select statement for resources
        if 'select' in kwargs:
            # User provided custom select statement
            cmd.extend(['-l', f"select={kwargs['select']}"])
        else:
            # Build select from nodes and tasks
            select_parts = []
            if 'nodes' in kwargs:
                nodes = kwargs['nodes']
                ncpus = kwargs.get('tasks', 1)
                select_parts.append(f"{nodes}:ncpus={ncpus}")

            if select_parts:
                cmd.extend(['-l', f"select={':'.join(select_parts)}"])

        if 'time_limit' in kwargs:
            cmd.extend(['-l', f"walltime={kwargs['time_limit']}"])

        if 'partition' in kwargs:
            cmd.extend(['-q', kwargs['partition']])

        if 'account' in kwargs:
            cmd.extend(['-P', kwargs['account']])

        if 'output' in kwargs:
            cmd.extend(['-o', kwargs['output']])

        if 'error' in kwargs:
            cmd.extend(['-e', kwargs['error']])

        # Handle job dependencies
        if 'depends_on' in kwargs:
            dep_list = kwargs['depends_on']
            if isinstance(dep_list, str):
                dep_list = [dep_list]
            if dep_list:
                # PBS dependency format: afterok:job_id1:job_id2
                dep_str = 'afterok:' + ':'.join(dep_list)
                cmd.extend(['-W', f'depend={dep_str}'])

        # Handle environment variables
        if 'env' in kwargs:
            env_vars = ','.join([f'{k}={v}' for k, v in kwargs['env'].items()])
            cmd.extend(['-v', env_vars])

        # Add script path
        cmd.append(script_path)

        logger.info(f"Submitting job: {' '.join(cmd)}")

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            # Parse job ID from output
            # Expected format: "12345.server.domain" or just "12345"
            job_id = result.stdout.strip()
            logger.info(f"Job submitted successfully: {job_id}")
            return job_id

        except subprocess.CalledProcessError as e:
            logger.error(f"Job submission failed: {e.stderr}")
            raise RuntimeError(f"qsub failed: {e.stderr}")

    def get_job_status(self, job_id: str) -> JobStatus:
        """
        Get job status using qstat

        Args:
            job_id: Job ID to query

        Returns:
            JobStatus enum

        Raises:
            ValueError: If job ID is invalid
        """
        cmd = [
            self.qstat_cmd,
            '-f',  # Full format
            '-F', 'json',  # JSON output (PBS Pro 19+)
            job_id
        ]

        # Try JSON format first (PBS Pro 19+)
        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            import json
            data = json.loads(result.stdout)

            if 'Jobs' in data and job_id in data['Jobs']:
                job_state = data['Jobs'][job_id].get('job_state', 'U')
                return self.STATUS_MAP.get(job_state, JobStatus.UNKNOWN)

        except (subprocess.CalledProcessError, json.JSONDecodeError, KeyError):
            # Fall back to standard qstat
            pass

        # Standard qstat format
        cmd = [self.qstat_cmd, job_id]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            # Parse output (second line contains job info)
            lines = result.stdout.strip().split('\n')
            if len(lines) >= 2:
                # Format: job_id user queue jobname sessid nds tsk mem reqtim S elaptim
                fields = lines[1].split()
                if len(fields) >= 10:
                    state = fields[9]
                    return self.STATUS_MAP.get(state, JobStatus.UNKNOWN)

            return JobStatus.UNKNOWN

        except subprocess.CalledProcessError:
            # Job not found
            logger.warning(f"Job {job_id} not found")
            raise ValueError(f"Job {job_id} not found")

    def get_job_info(self, job_id: str) -> JobInfo:
        """
        Get detailed job information using qstat -f

        Args:
            job_id: Job ID to query

        Returns:
            JobInfo object with job details

        Raises:
            ValueError: If job ID is invalid
        """
        cmd = [
            self.qstat_cmd,
            '-f',  # Full format
            job_id
        ]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            # Parse PBS qstat -f output
            job_data = self._parse_qstat_full(result.stdout)

            if not job_data:
                raise ValueError(f"Job {job_id} not found")

            # Extract job information
            job_state = job_data.get('job_state', 'U')

            # Parse exec_host for node list
            exec_host = job_data.get('exec_host', '')
            nodes = self._parse_exec_host(exec_host)

            # Parse resource list
            resources = job_data.get('Resource_List', {})

            # Get number of nodes and CPUs
            num_nodes = 0
            num_cores = 0
            if 'select' in resources:
                select_str = resources['select']
                num_nodes, num_cores = self._parse_select(select_str)
            elif 'nodes' in resources:
                num_nodes = int(resources['nodes'])
                if 'ncpus' in resources:
                    num_cores = int(resources['ncpus'])

            # Parse timestamps
            submit_time = self._parse_timestamp(job_data.get('ctime'))
            start_time = self._parse_timestamp(job_data.get('stime'))
            # PBS doesn't have end_time in qstat, only completion time in history

            # Get exit status
            exit_code = None
            if 'exit_status' in job_data:
                try:
                    exit_code = int(job_data['exit_status'])
                except ValueError:
                    pass

            return JobInfo(
                job_id=job_id,
                job_name=job_data.get('Job_Name', ''),
                status=self.STATUS_MAP.get(job_state, JobStatus.UNKNOWN),
                user=job_data.get('Job_Owner', '').split('@')[0],  # Remove @hostname
                nodes=nodes,
                num_nodes=num_nodes,
                num_cores=num_cores,
                submit_time=submit_time,
                start_time=start_time,
                end_time=None,
                time_limit=resources.get('walltime'),
                exit_code=exit_code,
                working_dir=job_data.get('PBS_O_WORKDIR')
            )

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to get job info: {e.stderr}")
            raise ValueError(f"Failed to get info for job {job_id}")

    def cancel_job(self, job_id: str) -> bool:
        """
        Cancel a job using qdel

        Args:
            job_id: Job ID to cancel

        Returns:
            True if cancellation successful

        Raises:
            RuntimeError: If cancellation fails
        """
        cmd = [self.qdel_cmd, job_id]

        try:
            subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )
            logger.info(f"Job {job_id} cancelled successfully")
            return True

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to cancel job: {e.stderr}")
            raise RuntimeError(f"qdel failed: {e.stderr}")

    def list_jobs(self, user: Optional[str] = None) -> List[JobInfo]:
        """
        List jobs for a user using qstat

        Args:
            user: Username (None for current user)

        Returns:
            List of JobInfo objects
        """
        cmd = [self.qstat_cmd]

        if user:
            cmd.extend(['-u', user])

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            jobs = []
            lines = result.stdout.strip().split('\n')

            # Skip header lines
            for line in lines[2:]:  # First 2 lines are headers
                if not line.strip():
                    continue

                # Parse qstat output
                fields = line.split()
                if len(fields) >= 10:
                    job_id = fields[0]

                    # Get detailed info for each job (could be optimized)
                    try:
                        job_info = self.get_job_info(job_id)
                        jobs.append(job_info)
                    except ValueError:
                        # Job disappeared, skip it
                        continue

            return jobs

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to list jobs: {e.stderr}")
            return []

    def get_node_list(self) -> List[str]:
        """
        Get list of available nodes using pbsnodes

        Returns:
            List of node names
        """
        cmd = [
            self.pbsnodes_cmd,
            '-a'  # All nodes
        ]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            nodes = []
            for line in result.stdout.strip().split('\n'):
                # Node names are at the start of lines without indentation
                if line and not line.startswith(' ') and not line.startswith('\t'):
                    node_name = line.strip()
                    if node_name:
                        nodes.append(node_name)

            return sorted(nodes)

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to get node list: {e.stderr}")
            return []

    def wait_for_job(self, job_id: str, timeout: Optional[int] = None) -> JobStatus:
        """
        Wait for a job to complete

        Args:
            job_id: Job ID to wait for
            timeout: Timeout in seconds (None for no timeout)

        Returns:
            Final job status

        Raises:
            TimeoutError: If timeout exceeded
        """
        start_time = time.time()
        poll_interval = 5  # seconds

        while True:
            try:
                status = self.get_job_status(job_id)

                # Check if job is in terminal state
                if status in (JobStatus.COMPLETED, JobStatus.FAILED,
                             JobStatus.CANCELLED, JobStatus.TIMEOUT):
                    return status

            except ValueError:
                # Job not found in qstat, assume completed
                return JobStatus.COMPLETED

            # Check timeout
            if timeout is not None:
                elapsed = time.time() - start_time
                if elapsed >= timeout:
                    raise TimeoutError(f"Timeout waiting for job {job_id}")

            time.sleep(poll_interval)

    def is_available(self) -> bool:
        """
        Check if PBS is available on this system

        Returns:
            True if qsub command is available
        """
        try:
            subprocess.run(
                [self.qsub_cmd, '--version'],
                capture_output=True,
                check=True
            )
            return True
        except (subprocess.CalledProcessError, FileNotFoundError):
            return False

    @staticmethod
    def _parse_qstat_full(output: str) -> Dict[str, any]:
        """
        Parse qstat -f output into a dictionary

        Args:
            output: qstat -f output

        Returns:
            Dictionary of job attributes
        """
        job_data = {}
        current_key = None
        current_value = []

        for line in output.split('\n'):
            if not line.strip():
                continue

            # Check if this is a continuation line (starts with whitespace)
            if line.startswith('\t') or line.startswith('    '):
                if current_key:
                    current_value.append(line.strip())
                continue

            # Save previous key-value pair
            if current_key:
                value = ' '.join(current_value)

                # Handle nested attributes (e.g., Resource_List.walltime)
                if '.' in current_key:
                    parent, child = current_key.split('.', 1)
                    if parent not in job_data:
                        job_data[parent] = {}
                    job_data[parent][child] = value
                else:
                    job_data[current_key] = value

            # Parse new key-value pair
            if ' = ' in line:
                key, value = line.split(' = ', 1)
                current_key = key.strip()
                current_value = [value.strip()]
            else:
                current_key = None
                current_value = []

        # Save last key-value pair
        if current_key:
            value = ' '.join(current_value)
            if '.' in current_key:
                parent, child = current_key.split('.', 1)
                if parent not in job_data:
                    job_data[parent] = {}
                job_data[parent][child] = value
            else:
                job_data[current_key] = value

        return job_data

    @staticmethod
    def _parse_exec_host(exec_host: str) -> List[str]:
        """
        Parse PBS exec_host string

        Args:
            exec_host: Execution host string (e.g., "node01/0+node01/1+node02/0")

        Returns:
            List of unique node names
        """
        if not exec_host:
            return []

        nodes = set()
        for part in exec_host.split('+'):
            if '/' in part:
                node_name = part.split('/')[0]
                nodes.add(node_name)

        return sorted(nodes)

    @staticmethod
    def _parse_select(select_str: str) -> tuple:
        """
        Parse PBS select statement

        Args:
            select_str: Select string (e.g., "2:ncpus=4:mem=8gb")

        Returns:
            Tuple of (num_nodes, num_cores)
        """
        num_nodes = 1
        num_cores = 1

        parts = select_str.split(':')

        # First part is number of chunks
        if parts:
            try:
                num_nodes = int(parts[0])
            except ValueError:
                pass

        # Look for ncpus
        for part in parts[1:]:
            if part.startswith('ncpus='):
                try:
                    num_cores = int(part.split('=')[1])
                except (ValueError, IndexError):
                    pass

        return num_nodes, num_cores * num_nodes

    @staticmethod
    def _parse_timestamp(timestamp_str: Optional[str]) -> Optional[datetime]:
        """
        Parse PBS timestamp format

        Args:
            timestamp_str: Timestamp string (Unix epoch)

        Returns:
            datetime object or None
        """
        if not timestamp_str:
            return None

        try:
            # PBS uses Unix epoch time
            return datetime.fromtimestamp(int(timestamp_str))
        except (ValueError, TypeError):
            return None
