//! Per-call and wire cost of the port, over the same real chapter bytes the JVM harness measures.
//!
//! Two numbers, deliberately separate:
//!  - `count` over the recorded byte arrays, borrowed (no copy, no JSON): the function's own cost, which is
//!    what a JNI bridge passing a `jbyteArray` would pay.
//!  - serde's cost to parse one recorded line: what fast-anything's JSON wire pays per call, and the reason
//!    its verify reports the port as slower despite the function itself being quick.
use std::time::Instant;

#[path = "../port.rs"]
mod port;

fn main() {
    let text = std::fs::read_to_string("recordings.jsonl").expect("recordings.jsonl");
    let lines: Vec<&str> = text.lines().filter(|l| !l.trim().is_empty()).collect();

    // Parse outside the timed region: the arrays are the inputs, not the work.
    let mut calls: Vec<Vec<i8>> = Vec::with_capacity(lines.len());
    for line in &lines {
        let v: serde_json::Value = serde_json::from_str(line).expect("line");
        let arr = v["args"][0].as_array().expect("args[0]");
        calls.push(arr.iter().map(|x| x.as_i64().unwrap_or(0) as i8).collect());
    }
    let bytes: usize = calls.iter().map(|c| c.len()).sum();
    println!("rust calls={} bytes={}", calls.len(), bytes);

    // warm the code paths once, then report three passes.
    let mut sink: i64 = 0;
    for c in &calls {
        sink += port::count_bytes(c) as i64;
    }
    for rep in 0..3 {
        let t0 = Instant::now();
        let mut words: i64 = 0;
        for c in &calls {
            words += port::count_bytes(c) as i64;
        }
        let dt = t0.elapsed();
        println!(
            "  rust rep={} words={} total={}us percall={:.3}us",
            rep,
            words,
            dt.as_micros(),
            dt.as_nanos() as f64 / calls.len() as f64 / 1000.0
        );
        sink += words;
    }

    // Control: a trivial pass over the same bytes, to separate "this loop is slow" from "this machine is
    // slow right now". A plain space count is the floor any byte loop here is measured against.
    let t0 = Instant::now();
    let mut spaces: usize = 0;
    for c in &calls {
        spaces += c.iter().filter(|&&b| b == 32).count();
    }
    let dt = t0.elapsed();
    println!(
        "  control spaces={} percall={:.3}us",
        spaces,
        dt.as_nanos() as f64 / calls.len() as f64 / 1000.0
    );

    // The wire: what parsing one recorded call's JSON costs, for comparison with the call itself.
    let t0 = Instant::now();
    for line in &lines {
        let v: serde_json::Value = serde_json::from_str(line).expect("line");
        std::hint::black_box(&v);
    }
    let dt = t0.elapsed();
    println!(
        "  wire json parse percall={:.3}us",
        dt.as_nanos() as f64 / lines.len() as f64 / 1000.0
    );
    println!("sink={sink}");
}
