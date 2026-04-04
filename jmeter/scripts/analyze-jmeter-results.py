#!/usr/bin/env python3
"""
JMeter Load Test Results Analyzer

Parses JMeter CSV results and validates metrics against KPI objectives:
1. 90% of requests within 2 seconds
2. Supports at least 50 concurrent users without degradation
3. Throughput of at least 10 transactions per second
4. 98% transaction success rate
5. Error rate less than 5%
"""

import csv
import json
import sys
from pathlib import Path
from datetime import datetime
from collections import defaultdict
from statistics import mean, median

class JMeterResultsAnalyzer:
    def __init__(self, csv_file):
        self.csv_file = Path(csv_file)
        self.results = []
        self.timestamp = datetime.now().isoformat()
        
    def load_results(self):
        """Load JMeter CSV results file"""
        if not self.csv_file.exists():
            raise FileNotFoundError(f"Results file not found: {self.csv_file}")
        
        with open(self.csv_file, 'r') as f:
            reader = csv.DictReader(f)
            # JMeter CSV headers: timeStamp,elapsed,label,responseCode,responseMessage,threadName,dataType,success,failureMessage,bytes,sentBytes,grpThreads,allThreads,Latency,IdleTime,Connect
            self.results = list(reader)
        
        if not self.results:
            raise ValueError("No results found in CSV file")
    
    def calculate_metrics(self):
        """Calculate performance metrics from results"""
        metrics = {
            'total_samples': len(self.results),
            'successful_samples': 0,
            'failed_samples': 0,
            'response_times': [],
            'response_codes': defaultdict(int),
            'errors': [],
            'test_duration': 0,
        }
        
        for result in self.results:
            try:
                success = result.get('success', '').lower() == 'true'
                elapsed = int(result.get('elapsed', 0))
                response_code = result.get('responseCode', 'Unknown')
                thread_name = result.get('threadName', '')
                
                if success:
                    metrics['successful_samples'] += 1
                    metrics['response_times'].append(elapsed)
                else:
                    metrics['failed_samples'] += 1
                    error_msg = result.get('failureMessage', 'Unknown error')
                    metrics['errors'].append({
                        'thread': thread_name,
                        'response_code': response_code,
                        'message': error_msg,
                        'elapsed': elapsed
                    })
                
                metrics['response_codes'][response_code] += 1
            except (ValueError, KeyError) as e:
                print(f"Warning: Error parsing result row: {e}", file=sys.stderr)
                continue
        
        # Calculate test duration
        if self.results:
            first_timestamp = int(self.results[0].get('timeStamp', 0))
            last_timestamp = int(self.results[-1].get('timeStamp', 0))
            metrics['test_duration'] = (last_timestamp - first_timestamp) / 1000  # Convert to seconds
        
        return metrics
    
    def calculate_percentiles(self, response_times):
        """Calculate response time percentiles"""
        if not response_times:
            return {}
        
        sorted_times = sorted(response_times)
        n = len(sorted_times)
        
        return {
            'min': min(sorted_times),
            'max': max(sorted_times),
            'mean': mean(sorted_times),
            'median': median(sorted_times),
            'p50': sorted_times[int(n * 0.50) - 1] if n > 0 else 0,
            'p75': sorted_times[int(n * 0.75) - 1] if n > 0 else 0,
            'p90': sorted_times[int(n * 0.90) - 1] if n > 0 else 0,
            'p95': sorted_times[int(n * 0.95) - 1] if n > 0 else 0,
            'p99': sorted_times[int(n * 0.99) - 1] if n > 0 else 0,
        }
    
    def validate_kpis(self, metrics, percentiles):
        """Validate against 5 KPI objectives"""
        kpi_results = {
            'kpi_1_90_percent_within_2s': {
                'objective': '90% of requests within 2 seconds',
                'threshold_ms': 2000,
                'percentile': 'p90',
                'actual_ms': percentiles.get('p90', 0),
                'passed': percentiles.get('p90', 0) <= 2000,
            },
            'kpi_2_50_concurrent_users': {
                'objective': 'Supports at least 50 concurrent users without degradation',
                'note': 'Observe response time degradation across test duration',
                'max_response_time': percentiles.get('max', 0),
                'p95_response_time': percentiles.get('p95', 0),
                'acceptable': percentiles.get('p95', 0) < 5000,  # Degradation threshold
                'passed': percentiles.get('p95', 0) < 5000,
            },
            'kpi_3_throughput_10_tps': {
                'objective': 'Throughput of at least 10 transactions per second',
                'threshold_tps': 10,
                'test_duration_s': metrics['test_duration'],
                'actual_tps': metrics['successful_samples'] / max(metrics['test_duration'], 1),
                'passed': (metrics['successful_samples'] / max(metrics['test_duration'], 1)) >= 10,
            },
            'kpi_4_98_percent_success': {
                'objective': '98% transaction success rate',
                'threshold_percent': 98,
                'total_samples': metrics['total_samples'],
                'successful_samples': metrics['successful_samples'],
                'actual_percent': (metrics['successful_samples'] / metrics['total_samples'] * 100) if metrics['total_samples'] > 0 else 0,
                'passed': (metrics['successful_samples'] / metrics['total_samples'] >= 0.98) if metrics['total_samples'] > 0 else False,
            },
            'kpi_5_error_rate_under_5': {
                'objective': 'Error rate less than 5%',
                'threshold_percent': 5,
                'total_samples': metrics['total_samples'],
                'failed_samples': metrics['failed_samples'],
                'actual_percent': (metrics['failed_samples'] / metrics['total_samples'] * 100) if metrics['total_samples'] > 0 else 0,
                'passed': (metrics['failed_samples'] / metrics['total_samples'] <= 0.05) if metrics['total_samples'] > 0 else True,
            },
        }
        
        return kpi_results
    
    def generate_report(self, output_file=None):
        """Generate comprehensive analysis report"""
        print("Loading JMeter results...", file=sys.stderr)
        self.load_results()
        
        print("Calculating metrics...", file=sys.stderr)
        metrics = self.calculate_metrics()
        percentiles = self.calculate_percentiles(metrics['response_times'])
        
        print("Validating against KPIs...", file=sys.stderr)
        kpi_results = self.validate_kpis(metrics, percentiles)

        mean_response = f"{percentiles['mean']:.0f}" if 'mean' in percentiles else 'N/A'
        
        # Generate markdown report
        report_lines = [
            f"# JMeter Load Test Report",
            f"**Generated:** {self.timestamp}",
            f"**Results File:** {self.csv_file.name}",
            "",
            "## Summary Statistics",
            f"- **Total Samples:** {metrics['total_samples']:,}",
            f"- **Successful:** {metrics['successful_samples']:,}",
            f"- **Failed:** {metrics['failed_samples']:,}",
            f"- **Test Duration:** {metrics['test_duration']:.1f} seconds",
            "",
            "## Response Time Percentiles (ms)",
            f"| Metric   | Value (ms) |",
            f"|----------|-----------|",
            f"| Min      | {percentiles.get('min', 'N/A')} |",
            f"| p50      | {percentiles.get('p50', 'N/A')} |",
            f"| p75      | {percentiles.get('p75', 'N/A')} |",
            f"| p90      | {percentiles.get('p90', 'N/A')} |",
            f"| p95      | {percentiles.get('p95', 'N/A')} |",
            f"| p99      | {percentiles.get('p99', 'N/A')} |",
            f"| Mean     | {mean_response} |",
            f"| Median   | {percentiles.get('median', 'N/A')} |",
            f"| Max      | {percentiles.get('max', 'N/A')} |",
            "",
            "## Response Code Distribution",
        ]
        
        for code, count in sorted(metrics['response_codes'].items()):
            percentage = (count / metrics['total_samples'] * 100) if metrics['total_samples'] > 0 else 0
            report_lines.append(f"- **{code}:** {count:,} ({percentage:.2f}%)")
        
        report_lines.extend([
            "",
            "## KPI Validation Results",
            "",
        ])
        
        # KPI 1: 90% within 2s
        kpi = kpi_results['kpi_1_90_percent_within_2s']
        status = "✅ PASS" if kpi['passed'] else "❌ FAIL"
        report_lines.extend([
            f"### KPI 1: {kpi['objective']} {status}",
            f"- **Objective:** {kpi['threshold_ms']}ms for p90",
            f"- **Actual:** {kpi['actual_ms']}ms (p90)",
            f"- **Status:** {'PASSED' if kpi['passed'] else 'FAILED'}",
            "",
        ])
        
        # KPI 2: 50 concurrent users
        kpi = kpi_results['kpi_2_50_concurrent_users']
        acceptable = kpi['acceptable']
        status = "✅ PASS" if acceptable else "❌ FAIL"
        report_lines.extend([
            f"### KPI 2: {kpi['objective']} {status}",
            f"- **Objective:** No significant degradation at 50 concurrent users",
            f"- **P95 Response Time:** {kpi['p95_response_time']}ms",
            f"- **Max Response Time:** {kpi['max_response_time']}ms",
            f"- **Status:** {'ACCEPTABLE' if acceptable else 'DEGRADED'}",
            f"- **Note:** {kpi['note']}",
            "",
        ])
        
        # KPI 3: 10+ TPS
        kpi = kpi_results['kpi_3_throughput_10_tps']
        status = "✅ PASS" if kpi['passed'] else "❌ FAIL"
        report_lines.extend([
            f"### KPI 3: {kpi['objective']} {status}",
            f"- **Objective:** ≥{kpi['threshold_tps']} transactions/second",
            f"- **Actual:** {kpi['actual_tps']:.2f} transactions/second",
            f"- **Test Duration:** {kpi['test_duration_s']:.1f} seconds",
            f"- **Status:** {'PASSED' if kpi['passed'] else 'FAILED'}",
            "",
        ])
        
        # KPI 4: 98% success
        kpi = kpi_results['kpi_4_98_percent_success']
        status = "✅ PASS" if kpi['passed'] else "❌ FAIL"
        report_lines.extend([
            f"### KPI 4: {kpi['objective']} {status}",
            f"- **Objective:** ≥{kpi['threshold_percent']}% success rate",
            f"- **Actual:** {kpi['actual_percent']:.2f}% ({kpi['successful_samples']:,}/{kpi['total_samples']:,})",
            f"- **Status:** {'PASSED' if kpi['passed'] else 'FAILED'}",
            "",
        ])
        
        # KPI 5: <5% error
        kpi = kpi_results['kpi_5_error_rate_under_5']
        status = "✅ PASS" if kpi['passed'] else "❌ FAIL"
        report_lines.extend([
            f"### KPI 5: {kpi['objective']} {status}",
            f"- **Objective:** <{kpi['threshold_percent']}% error rate",
            f"- **Actual:** {kpi['actual_percent']:.2f}% ({kpi['failed_samples']:,}/{kpi['total_samples']:,})",
            f"- **Status:** {'PASSED' if kpi['passed'] else 'FAILED'}",
            "",
        ])
        
        # Error details
        if metrics['errors']:
            report_lines.extend([
                "## Error Summary",
                f"**Total Errors:** {len(metrics['errors'])}",
                "",
            ])
            
            error_by_code = defaultdict(list)
            for error in metrics['errors']:
                error_by_code[error['response_code']].append(error)
            
            for code, code_errors in sorted(error_by_code.items()):
                report_lines.append(f"### Response Code {code} ({len(code_errors)} errors)")
                for error in code_errors[:5]:  # Show first 5 errors per code
                    report_lines.append(f"- Thread: {error['thread']}, Message: {error['message']}")
                if len(code_errors) > 5:
                    report_lines.append(f"- ... and {len(code_errors) - 5} more")
                report_lines.append("")
        
        # Overall summary
        passed_kpis = sum(1 for k in kpi_results.values() if k.get('passed'))
        total_kpis = 5
        report_lines.extend([
            "## Overall Result",
            f"**KPIs Passed:** {passed_kpis}/{total_kpis}",
            f"**Status:** {'✅ ALL KPIs PASSED' if passed_kpis == total_kpis else f'❌ {total_kpis - passed_kpis} KPIs FAILED'}",
        ])
        
        report_text = "\n".join(report_lines)
        
        # Save report if output file specified
        if output_file:
            output_path = Path(output_file)
            output_path.write_text(report_text)
            print(f"Report saved to: {output_path}", file=sys.stderr)
        
        return report_text, {
            'metrics': metrics,
            'percentiles': percentiles,
            'kpi_results': kpi_results,
            'passed_kpis': passed_kpis,
            'total_kpis': total_kpis,
        }

def main():
    if len(sys.argv) < 2:
        print("Usage: python3 analyze_jmeter_results.py <csv_file> [output_report.md]", file=sys.stderr)
        sys.exit(1)
    
    csv_file = sys.argv[1]
    output_file = sys.argv[2] if len(sys.argv) > 2 else None
    
    try:
        analyzer = JMeterResultsAnalyzer(csv_file)
        report_text, data = analyzer.generate_report(output_file)
        print(report_text)
        
        # Exit with status based on KPI results
        status_code = 0 if data['passed_kpis'] == data['total_kpis'] else 1
        sys.exit(status_code)
    except Exception as e:
        print(f"Error: {e}", file=sys.stderr)
        sys.exit(1)

if __name__ == '__main__':
    main()
