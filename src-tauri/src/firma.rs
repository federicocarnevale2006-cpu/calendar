//! Controllo della FIRMA degli aggiornamenti del PC (Ed25519). La chiave pubblica e' incorporata nel programma; quella privata
//! sta solo nei Secrets di GitHub. Un file senza firma valida non si installa mai, anche se qualcuno cambiasse il sito.
use base64::{engine::general_purpose::STANDARD, Engine};
use ed25519_dalek::{Signature, Verifier, VerifyingKey};
use sha2::{Digest, Sha256};

/// Chiave pubblica Ed25519 (base64) con cui si controllano gli aggiornamenti.
pub const PUBLIC_KEY_B64: &str = "qJLTxlNBTzCTWwJ2kl5Zl1J9xc3e6UpwkwiTW2GoGhE=";

pub fn message(build: u64, exe: &[u8]) -> String {
    let h = Sha256::digest(exe);
    let hex: String = h.iter().map(|b| format!("{b:02x}")).collect();
    format!("Calendario|{build}|{hex}")
}

pub fn verify_with(public_b64: &str, build: u64, exe: &[u8], sig_b64: &str) -> Result<(), String> {
    let pk: [u8; 32] = STANDARD
        .decode(public_b64.trim())
        .map_err(|_| "chiave pubblica non valida")?
        .try_into()
        .map_err(|_| "chiave pubblica non valida")?;
    let key = VerifyingKey::from_bytes(&pk).map_err(|_| "chiave pubblica non valida")?;
    let sg: [u8; 64] = STANDARD
        .decode(sig_b64.trim())
        .map_err(|_| "firma non valida")?
        .try_into()
        .map_err(|_| "firma non valida")?;
    key.verify(message(build, exe).as_bytes(), &Signature::from_bytes(&sg))
        .map_err(|_| "firma dell'aggiornamento NON valida: non installato".to_string())
}

pub fn verify(build: u64, exe: &[u8], sig_b64: &str) -> Result<(), String> {
    verify_with(PUBLIC_KEY_B64, build, exe, sig_b64)
}

#[cfg(test)]
mod prove {
    use super::*;
    use ed25519_dalek::{Signer, SigningKey};

    fn coppia() -> (String, SigningKey) {
        let sk = SigningKey::from_bytes(&[7u8; 32]);
        (STANDARD.encode(sk.verifying_key().to_bytes()), sk)
    }
    fn firma(sk: &SigningKey, build: u64, exe: &[u8]) -> String {
        STANDARD.encode(sk.sign(message(build, exe).as_bytes()).to_bytes())
    }

    #[test]
    fn firma_giusta_passa() {
        let (p, sk) = coppia();
        let exe = b"MZ programma di prova".to_vec();
        assert!(verify_with(&p, 40, &exe, &firma(&sk, 40, &exe)).is_ok());
    }
    #[test]
    fn file_cambiato_non_passa() {
        let (p, sk) = coppia();
        let exe = b"MZ programma".to_vec();
        let f = firma(&sk, 40, &exe);
        assert!(verify_with(&p, 40, b"MZ programma!", &f).is_err());
    }
    #[test]
    fn numero_di_versione_diverso_non_passa() {
        let (p, sk) = coppia();
        let exe = b"MZ x".to_vec();
        assert!(verify_with(&p, 41, &exe, &firma(&sk, 40, &exe)).is_err());
    }
    #[test]
    fn firma_di_un_altro_non_passa() {
        let (p, _) = coppia();
        let altro = SigningKey::from_bytes(&[9u8; 32]);
        let exe = b"MZ x".to_vec();
        assert!(verify_with(&p, 40, &exe, &firma(&altro, 40, &exe)).is_err());
    }
    #[test]
    fn firma_mancante_o_rotta_non_passa() {
        let (p, _) = coppia();
        let exe = b"MZ x".to_vec();
        for s in ["", "abc", "!!!!", &STANDARD.encode([0u8; 64]), &STANDARD.encode([0u8; 10])] {
            assert!(verify_with(&p, 40, &exe, s).is_err());
        }
    }
    #[test]
    fn la_chiave_incorporata_e_valida() {
        let k: [u8; 32] = STANDARD.decode(PUBLIC_KEY_B64).unwrap().try_into().unwrap();
        assert!(VerifyingKey::from_bytes(&k).is_ok());
    }
}
