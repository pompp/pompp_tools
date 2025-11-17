#!/usr/bin/env python3
"""
Example of using the PomPP scheduler integration framework

This example demonstrates:
- Auto-detecting the scheduler
- Submitting jobs
- Monitoring job status
- Waiting for job completion
- Retrieving job information

Copyright (c) 2024, The PomPP research team.
Version 2.0
"""

import sys
import logging
import time
from pathlib import Path

# Add scripts directory to path
sys.path.insert(0, str(Path(__file__).parent.parent / 'scripts'))

from scheduler import (
    create_scheduler,
    detect_scheduler,
    get_available_schedulers,
    JobStatus
)

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)

logger = logging.getLogger(__name__)


def example_basic_job_submission():
    """
    Example 1: Basic job submission
    """
    print("\n" + "=" * 60)
    print("Example 1: Basic Job Submission")
    print("=" * 60)

    # Auto-detect scheduler
    scheduler = create_scheduler()
    if scheduler is None:
        print("ERROR: No scheduler available on this system")
        return

    detected_type = detect_scheduler()
    print(f"Using scheduler: {detected_type}")

    # Create a simple job script
    script_path = "/tmp/test_job.sh"
    with open(script_path, 'w') as f:
        f.write("""#!/bin/bash
echo "Job started at $(date)"
echo "Running on host: $(hostname)"
echo "Working directory: $(pwd)"
sleep 10
echo "Job completed at $(date)"
""")

    # Submit the job
    print("\nSubmitting job...")
    try:
        job_id = scheduler.submit_job(
            script_path,
            job_name="pompp_test",
            nodes=1,
            tasks=1,
            time_limit="00:05:00",
            output="/tmp/test_job.out",
            error="/tmp/test_job.err"
        )
        print(f"Job submitted successfully: {job_id}")

        # Monitor job status
        print("\nMonitoring job status...")
        while True:
            status = scheduler.get_job_status(job_id)
            print(f"  Status: {status.value}")

            if status in (JobStatus.COMPLETED, JobStatus.FAILED,
                         JobStatus.CANCELLED, JobStatus.TIMEOUT):
                break

            time.sleep(2)

        print(f"\nFinal status: {status.value}")

    except Exception as e:
        print(f"ERROR: {e}")


def example_job_dependencies():
    """
    Example 2: Job dependencies
    """
    print("\n" + "=" * 60)
    print("Example 2: Job Dependencies")
    print("=" * 60)

    scheduler = create_scheduler()
    if scheduler is None:
        print("ERROR: No scheduler available on this system")
        return

    # Create two job scripts
    script1_path = "/tmp/job1.sh"
    with open(script1_path, 'w') as f:
        f.write("""#!/bin/bash
echo "Job 1: Processing data..."
sleep 5
echo "Job 1: Complete"
""")

    script2_path = "/tmp/job2.sh"
    with open(script2_path, 'w') as f:
        f.write("""#!/bin/bash
echo "Job 2: Analyzing results from Job 1..."
sleep 5
echo "Job 2: Complete"
""")

    try:
        # Submit first job
        print("Submitting Job 1...")
        job1_id = scheduler.submit_job(
            script1_path,
            job_name="pompp_job1",
            nodes=1,
            tasks=1,
            time_limit="00:05:00"
        )
        print(f"Job 1 submitted: {job1_id}")

        # Submit second job with dependency on first
        print("\nSubmitting Job 2 (depends on Job 1)...")
        job2_id = scheduler.submit_job(
            script2_path,
            job_name="pompp_job2",
            nodes=1,
            tasks=1,
            time_limit="00:05:00",
            depends_on=[job1_id]
        )
        print(f"Job 2 submitted: {job2_id}")

        print("\nJob 2 will wait for Job 1 to complete before running")

    except Exception as e:
        print(f"ERROR: {e}")


def example_job_info():
    """
    Example 3: Retrieving detailed job information
    """
    print("\n" + "=" * 60)
    print("Example 3: Retrieving Job Information")
    print("=" * 60)

    scheduler = create_scheduler()
    if scheduler is None:
        print("ERROR: No scheduler available on this system")
        return

    # List all jobs for current user
    print("Listing all jobs for current user...")
    try:
        jobs = scheduler.list_jobs()

        if not jobs:
            print("No jobs found")
            return

        print(f"\nFound {len(jobs)} job(s):")
        for job in jobs:
            print(f"\n  Job ID: {job.job_id}")
            print(f"  Name: {job.job_name}")
            print(f"  Status: {job.status.value}")
            print(f"  User: {job.user}")
            print(f"  Nodes: {job.num_nodes}")
            print(f"  Cores: {job.num_cores}")
            if job.submit_time:
                print(f"  Submit time: {job.submit_time}")
            if job.start_time:
                print(f"  Start time: {job.start_time}")

    except Exception as e:
        print(f"ERROR: {e}")


def example_wait_for_job():
    """
    Example 4: Wait for job completion with timeout
    """
    print("\n" + "=" * 60)
    print("Example 4: Wait for Job with Timeout")
    print("=" * 60)

    scheduler = create_scheduler()
    if scheduler is None:
        print("ERROR: No scheduler available on this system")
        return

    script_path = "/tmp/long_job.sh"
    with open(script_path, 'w') as f:
        f.write("""#!/bin/bash
echo "Starting long job..."
sleep 30
echo "Job complete"
""")

    try:
        print("Submitting job...")
        job_id = scheduler.submit_job(
            script_path,
            job_name="pompp_long_job",
            nodes=1,
            tasks=1,
            time_limit="00:05:00"
        )
        print(f"Job submitted: {job_id}")

        print("\nWaiting for job completion (timeout: 60 seconds)...")
        try:
            final_status = scheduler.wait_for_job(job_id, timeout=60)
            print(f"Job completed with status: {final_status.value}")
        except TimeoutError:
            print("Timeout waiting for job!")
            print("Cancelling job...")
            scheduler.cancel_job(job_id)

    except Exception as e:
        print(f"ERROR: {e}")


def example_node_list():
    """
    Example 5: Get available nodes
    """
    print("\n" + "=" * 60)
    print("Example 5: Get Available Nodes")
    print("=" * 60)

    scheduler = create_scheduler()
    if scheduler is None:
        print("ERROR: No scheduler available on this system")
        return

    try:
        nodes = scheduler.get_node_list()
        print(f"Found {len(nodes)} node(s):")
        for i, node in enumerate(nodes[:10], 1):  # Show first 10
            print(f"  {i}. {node}")

        if len(nodes) > 10:
            print(f"  ... and {len(nodes) - 10} more")

    except Exception as e:
        print(f"ERROR: {e}")


def main():
    """
    Main function - run all examples
    """
    print("=" * 60)
    print("PomPP Scheduler Integration Examples")
    print("=" * 60)

    # Check available schedulers
    available = get_available_schedulers()
    print("\nAvailable schedulers:")
    for name, is_available in available.items():
        status = "✓" if is_available else "✗"
        print(f"  {status} {name.upper()}")

    detected = detect_scheduler()
    if detected:
        print(f"\nAuto-detected scheduler: {detected.upper()}")
    else:
        print("\nNo scheduler detected. Examples will not run.")
        print("\nThis framework supports:")
        print("  - Slurm")
        print("  - PBS/PBS Pro")
        return

    # Run examples (uncomment the ones you want to run)
    print("\n" + "=" * 60)
    print("Running Examples")
    print("=" * 60)
    print("\nNOTE: Uncomment the examples you want to run in main()")
    print("      Some examples submit actual jobs to the scheduler!")

    # Uncomment to run specific examples:
    # example_basic_job_submission()
    # example_job_dependencies()
    # example_job_info()
    # example_wait_for_job()
    # example_node_list()

    print("\n" + "=" * 60)
    print("Examples Complete")
    print("=" * 60)


if __name__ == '__main__':
    main()
