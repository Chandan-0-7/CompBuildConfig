use std::{env, fs, path::PathBuf};

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let args: Vec<_> = env::args_os().skip(1).collect();
    if args.len() != 2 { return Err("Usage: comp-build-config INPUT.cfg OUTPUT.kt".into()); }
    let source = comp_build_config::generate(&fs::read_to_string(&args[0])?)?;
    let output = PathBuf::from(&args[1]);
    if output.extension().and_then(|s| s.to_str()) != Some("kt") {
        return Err("Expected a .kt output path".into());
    }
    if let Some(parent) = output.parent() { fs::create_dir_all(parent)?; }
    fs::write(output, source)?;
    Ok(())
}
