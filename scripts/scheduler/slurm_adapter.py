#!/usr/bin/env python3
"""
Slurm scheduler adapter for PomPP Tools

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


class SlurmAdapter(SchedulerInterface):
    """
    Slurm workload manager adapter

    Supports Slurm 17.x through 23.x
    """

    # Map Slurm job states to our JobStatus enum
    STATUS_MAP = {
        'PENDING': JobStatus.PENDING,
        'PD': JobStatus.PENDING,
        'RUNNING': JobStatus.RUNNING,
        'R': JobStatus.RUNNING,
        'COMPLETED': JobStatus.COMPLETED,
        'CD': JobStatus.COMPLETED,
        'FAILED': JobStatus.FAILED,
        'F': JobStatus.FAILED,
        'CANCELLED': JobStatus.CANCELLED,
        'CA': JobStatus.CANCELLED,
        'TIMEOUT': JobStatus.TIMEOUT,
        'TO': JobStatus.TIMEOUT,
        'NODE_FAIL': JobStatus.FAILED,
        'NF': JobStatus.FAILED,
        'PREEMPTED': JobStatus.CANCELLED,
        'PR': JobStatus.CANCELLED,
    }

    def __init__(self, config: Optional[Dict] = None):
        """
        Initialize Slurm adapter

        Args:
            config: Optional configuration dictionary
                - sbatch_cmd: Path to sbatch (default: 'sbatch')
                - squeue_cmd: Path to squeue (default: 'squeue')
                - sacct_cmd: Path to sacct (default: 'sacct')
                - scancel_cmd: Path to scancel (default: 'scancel')
                - sinfo_cmd: Path to sinfo (default: 'sinfo')
        """
        super().__init__(config)
        self.sbatch_cmd = self.config.get('sbatch_cmd', 'sbatch')
        self.squeue_cmd = self.config.get('squeue_cmd', 'squeue')
        self.sacct_cmd = self.config.get('sacct_cmd', 'sacct')
        self.scancel_cmd = self.config.get('scancel_cmd', 'scancel')
        self.sinfo_cmd = self.config.get('sinfo_cmd', 'sinfo')

    def submit_job(self, script_path: str, **kwargs) -> str:
        """
        Submit a job to Slurm using sbatch

        Args:
            script_path: Path to job script
            **kwargs: Submission options
                - job_name: Job name
                - nodes: Number of nodes
                - tasks: Number of tasks/processes
                - cpus_per_task: CPUs per task
                - time_limit: Time limit (HH:MM:SS or minutes)
                - partition: Partition/queue name
                - depends_on: List of job IDs to depend on
                - output: Output file path
                - error: Error file path
                - env: Environment variables dict
                - account: Account to charge
                - qos: Quality of service
                - exclusive: Request exclusive node access

        Returns:
            Job ID string

        Raises:
            RuntimeError: If submission fails
        """
        cmd = [self.sbatch_cmd]

        # Build sbatch options
        if 'job_name' in kwargs:
            cmd.extend(['--job-name', kwargs['job_name']])

        if 'nodes' in kwargs:
            cmd.extend(['--nodes', str(kwargs['nodes'])])

        if 'tasks' in kwargs:
            cmd.extend(['--ntasks', str(kwargs['tasks'])])

        if 'cpus_per_task' in kwargs:
            cmd.extend(['--cpus-per-task', str(kwargs['cpus_per_task'])])

        if 'time_limit' in kwargs:
            cmd.extend(['--time', str(kwargs['time_limit'])])

        if 'partition' in kwargs:
            cmd.extend(['--partition', kwargs['partition']])

        if 'account' in kwargs:
            cmd.extend(['--account', kwargs['account']])

        if 'qos' in kwargs:
            cmd.extend(['--qos', kwargs['qos']])

        if 'output' in kwargs:
            cmd.extend(['--output', kwargs['output']])

        if 'error' in kwargs:
            cmd.extend(['--error', kwargs['error']])

        if kwargs.get('exclusive', False):
            cmd.append('--exclusive')

        # Handle job dependencies
        if 'depends_on' in kwargs:
            dep_list = kwargs['depends_on']
            if isinstance(dep_list, str):
                dep_list = [dep_list]
            if dep_list:
                dep_str = 'afterok:' + ':'.join(dep_list)
                cmd.extend(['--dependency', dep_str])

        # Handle environment variables
        if 'env' in kwargs:
            for key, value in kwargs['env'].items():
                cmd.extend(['--export', f'{key}={value}'])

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
            # Expected format: "Submitted batch job 12345"
            match = re.search(r'Submitted batch job (\d+)', result.stdout)
            if match:
                job_id = match.group(1)
                logger.info(f"Job submitted successfully: {job_id}")
                return job_id
            else:
                raise RuntimeError(f"Failed to parse job ID from sbatch output: {result.stdout}")

        except subprocess.CalledProcessError as e:
            logger.error(f"Job submission failed: {e.stderr}")
            raise RuntimeError(f"sbatch failed: {e.stderr}")

    def get_job_status(self, job_id: str) -> JobStatus:
        """
        Get job status using squeue

        Args:
            job_id: Job ID to query

        Returns:
            JobStatus enum

        Raises:
            ValueError: If job ID is invalid
        """
        cmd = [
            self.squeue_cmd,
            '--job', job_id,
            '--format', '%T',
            '--noheader'
        ]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            status_str = result.stdout.strip()
            if not status_str:
                # Job not in queue, check sacct for completed jobs
                return self._get_completed_job_status(job_id)

            return self.STATUS_MAP.get(status_str, JobStatus.UNKNOWN)

        except subprocess.CalledProcessError:
            # Job not found in squeue, check sacct
            return self._get_completed_job_status(job_id)

    def _get_completed_job_status(self, job_id: str) -> JobStatus:
        """
        Get status of completed job from sacct

        Args:
            job_id: Job ID to query

        Returns:
            JobStatus enum
        """
        cmd = [
            self.sacct_cmd,
            '--job', job_id,
            '--format', 'State',
            '--noheader',
            '--parsable2'
        ]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            lines = result.stdout.strip().split('\n')
            if lines:
                # First line is the job status (not job steps)
                status_str = lines[0].strip()
                return self.STATUS_MAP.get(status_str, JobStatus.UNKNOWN)

            return JobStatus.UNKNOWN

        except subprocess.CalledProcessError:
            return JobStatus.UNKNOWN

    def get_job_info(self, job_id: str) -> JobInfo:
        """
        Get detailed job information using sacct

        Args:
            job_id: Job ID to query

        Returns:
            JobInfo object with job details

        Raises:
            ValueError: If job ID is invalid
        """
        cmd = [
            self.sacct_cmd,
            '--job', job_id,
            '--format', 'JobID,JobName,State,User,NodeList,NNodes,NCPUS,Submit,Start,End,TimeLimit,ExitCode,WorkDir',
            '--noheader',
            '--parsable2'
        ]

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            lines = result.stdout.strip().split('\n')
            if not lines or not lines[0]:
                raise ValueError(f"Job {job_id} not found")

            # Parse first line (main job, not job steps)
            fields = lines[0].split('|')
            if len(fields) < 13:
                raise ValueError(f"Invalid sacct output for job {job_id}")

            # Parse node list
            node_list_str = fields[4]
            nodes = self._parse_node_list(node_list_str) if node_list_str else []

            # Parse timestamps
            submit_time = self._parse_timestamp(fields[7])
            start_time = self._parse_timestamp(fields[8])
            end_time = self._parse_timestamp(fields[9])

            # Parse exit code
            exit_code_str = fields[11]
            exit_code = None
            if exit_code_str and ':' in exit_code_str:
                exit_code = int(exit_code_str.split(':')[0])

            return JobInfo(
                job_id=job_id,
                job_name=fields[1],
                status=self.STATUS_MAP.get(fields[2], JobStatus.UNKNOWN),
                user=fields[3],
                nodes=nodes,
                num_nodes=int(fields[5]) if fields[5] else 0,
                num_cores=int(fields[6]) if fields[6] else 0,
                submit_time=submit_time,
                start_time=start_time,
                end_time=end_time,
                time_limit=fields[10] if fields[10] else None,
                exit_code=exit_code,
                working_dir=fields[12] if fields[12] else None
            )

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to get job info: {e.stderr}")
            raise ValueError(f"Failed to get info for job {job_id}")

    def cancel_job(self, job_id: str) -> bool:
        """
        Cancel a job using scancel

        Args:
            job_id: Job ID to cancel

        Returns:
            True if cancellation successful

        Raises:
            RuntimeError: If cancellation fails
        """
        cmd = [self.scancel_cmd, job_id]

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
            raise RuntimeError(f"scancel failed: {e.stderr}")

    def list_jobs(self, user: Optional[str] = None) -> List[JobInfo]:
        """
        List jobs for a user using squeue

        Args:
            user: Username (None for current user)

        Returns:
            List of JobInfo objects
        """
        cmd = [
            self.squeue_cmd,
            '--format', '%i|%j|%T|%u|%N|%D|%C|%V|%S|%e|%l',
            '--noheader'
        ]

        if user:
            cmd.extend(['--user', user])

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                check=True
            )

            jobs = []
            for line in result.stdout.strip().split('\n'):
                if not line:
                    continue

                fields = line.split('|')
                if len(fields) < 11:
                    continue

                nodes = self._parse_node_list(fields[4]) if fields[4] else []

                jobs.append(JobInfo(
                    job_id=fields[0],
                    job_name=fields[1],
                    status=self.STATUS_MAP.get(fields[2], JobStatus.UNKNOWN),
                    user=fields[3],
                    nodes=nodes,
                    num_nodes=int(fields[5]) if fields[5] else 0,
                    num_cores=int(fields[6]) if fields[6] else 0,
                    submit_time=self._parse_timestamp(fields[7]),
                    start_time=self._parse_timestamp(fields[8]),
                    end_time=self._parse_timestamp(fields[9]),
                    time_limit=fields[10] if fields[10] else None
                ))

            return jobs

        except subprocess.CalledProcessError as e:
            logger.error(f"Failed to list jobs: {e.stderr}")
            return []

    def get_node_list(self) -> List[str]:
        """
        Get list of available nodes using sinfo

        Returns:
            List of node names
        """
        cmd = [
            self.sinfo_cmd,
            '--format', '%N',
            '--noheader'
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
                if line:
                    # Parse node range format (e.g., "node[01-10]")
                    nodes.extend(self._parse_node_list(line))

            return sorted(set(nodes))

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
            status = self.get_job_status(job_id)

            # Check if job is in terminal state
            if status in (JobStatus.COMPLETED, JobStatus.FAILED,
                         JobStatus.CANCELLED, JobStatus.TIMEOUT):
                return status

            # Check timeout
            if timeout is not None:
                elapsed = time.time() - start_time
                if elapsed >= timeout:
                    raise TimeoutError(f"Timeout waiting for job {job_id}")

            time.sleep(poll_interval)

    def is_available(self) -> bool:
        """
        Check if Slurm is available on this system

        Returns:
            True if sbatch command is available
        """
        try:
            subprocess.run(
                [self.sbatch_cmd, '--version'],
                capture_output=True,
                check=True
            )
            return True
        except (subprocess.CalledProcessError, FileNotFoundError):
            return False

    @staticmethod
    def _parse_node_list(node_str: str) -> List[str]:
        """
        Parse Slurm node list format (e.g., "node[01-03,05]" -> ["node01", "node02", "node03", "node05"])

        Args:
            node_str: Node list string

        Returns:
            List of node names
        """
        if not node_str or node_str == 'None assigned':
            return []

        nodes = []

        # Match patterns like "node[01-03,05]"
        match = re.match(r'([a-zA-Z0-9_-]+)\[([0-9,-]+)\]', node_str)
        if match:
            prefix = match.group(1)
            ranges = match.group(2)

            for part in ranges.split(','):
                if '-' in part:
                    # Range: 01-03
                    start, end = part.split('-')
                    width = len(start)
                    for i in range(int(start), int(end) + 1):
                        nodes.append(f"{prefix}{i:0{width}d}")
                else:
                    # Single node: 05
                    nodes.append(f"{prefix}{part}")
        else:
            # Simple node name without range
            nodes.append(node_str)

        return nodes

    @staticmethod
    def _parse_timestamp(timestamp_str: str) -> Optional[datetime]:
        """
        Parse Slurm timestamp format

        Args:
            timestamp_str: Timestamp string

        Returns:
            datetime object or None
        """
        if not timestamp_str or timestamp_str in ('Unknown', 'N/A'):
            return None

        try:
            # Slurm format: 2024-11-17T10:30:45
            return datetime.strptime(timestamp_str, '%Y-%m-%dT%H:%M:%S')
        except ValueError:
            try:
                # Alternative format: 2024-11-17 10:30:45
                return datetime.strptime(timestamp_str, '%Y-%m-%d %H:%M:%S')
            except ValueError:
                return None
