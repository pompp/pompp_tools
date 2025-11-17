#!/usr/bin/env python3
"""
Base scheduler interface for PomPP Tools

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

from abc import ABC, abstractmethod
from enum import Enum
from dataclasses import dataclass
from typing import List, Optional, Dict
from datetime import datetime


class JobStatus(Enum):
    """Job status enumeration"""
    PENDING = "PD"      # Job is waiting in queue
    RUNNING = "R"       # Job is currently running
    COMPLETED = "CD"    # Job completed successfully
    FAILED = "F"        # Job failed
    CANCELLED = "CA"    # Job was cancelled
    TIMEOUT = "TO"      # Job exceeded time limit
    UNKNOWN = "U"       # Unknown status


@dataclass
class JobInfo:
    """Job information data class"""
    job_id: str
    job_name: str
    status: JobStatus
    user: str
    nodes: List[str]
    num_nodes: int
    num_cores: int
    submit_time: Optional[datetime] = None
    start_time: Optional[datetime] = None
    end_time: Optional[datetime] = None
    time_limit: Optional[str] = None
    exit_code: Optional[int] = None
    working_dir: Optional[str] = None


class SchedulerInterface(ABC):
    """
    Abstract base class for job scheduler interfaces

    Subclasses must implement methods for submitting, monitoring,
    and controlling jobs on different HPC schedulers.
    """

    def __init__(self, config: Optional[Dict] = None):
        """
        Initialize scheduler interface

        Args:
            config: Optional configuration dictionary
        """
        self.config = config or {}

    @abstractmethod
    def submit_job(self, script_path: str, **kwargs) -> str:
        """
        Submit a job to the scheduler

        Args:
            script_path: Path to job script
            **kwargs: Additional submission options
                - job_name: Job name
                - nodes: Number of nodes
                - tasks: Number of tasks/processes
                - time_limit: Time limit (HH:MM:SS)
                - partition: Partition/queue name
                - depends_on: List of job IDs to depend on
                - output: Output file path
                - error: Error file path
                - env: Environment variables dict

        Returns:
            Job ID string

        Raises:
            RuntimeError: If submission fails
        """
        pass

    @abstractmethod
    def get_job_status(self, job_id: str) -> JobStatus:
        """
        Get job status

        Args:
            job_id: Job ID to query

        Returns:
            JobStatus enum

        Raises:
            ValueError: If job ID is invalid
        """
        pass

    @abstractmethod
    def get_job_info(self, job_id: str) -> JobInfo:
        """
        Get detailed job information

        Args:
            job_id: Job ID to query

        Returns:
            JobInfo object with job details

        Raises:
            ValueError: If job ID is invalid
        """
        pass

    @abstractmethod
    def cancel_job(self, job_id: str) -> bool:
        """
        Cancel a job

        Args:
            job_id: Job ID to cancel

        Returns:
            True if cancellation successful

        Raises:
            RuntimeError: If cancellation fails
        """
        pass

    @abstractmethod
    def list_jobs(self, user: Optional[str] = None) -> List[JobInfo]:
        """
        List jobs for a user

        Args:
            user: Username (None for current user)

        Returns:
            List of JobInfo objects
        """
        pass

    @abstractmethod
    def get_node_list(self) -> List[str]:
        """
        Get list of available nodes

        Returns:
            List of node names
        """
        pass

    @abstractmethod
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
        pass

    def is_available(self) -> bool:
        """
        Check if scheduler is available on this system

        Returns:
            True if scheduler commands are available
        """
        return False
