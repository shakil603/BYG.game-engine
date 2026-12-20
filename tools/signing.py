#!/usr/bin/env python3
"""BYG's independent persistent release identity. Never use Android's debug key."""
from pathlib import Path
import hashlib,os,secrets,subprocess
ROOT=Path(__file__).resolve().parent.parent
HOME=Path(os.environ.get('BYG_SIGNING_HOME',Path.home()/'.config/byg-signing'))

def identity():
    HOME.mkdir(parents=True,exist_ok=True);HOME.chmod(0o700)
    key=HOME/'byg-release.p12';password_file=HOME/'store-password';public=ROOT/'branding/byg-release-cert.pem'
    if public.exists() and (not key.exists() or not password_file.exists()):raise RuntimeError('Restore the existing private BYG signing key/password. A replacement would break future BYG updates.')
    if not key.exists():
        if password_file.exists():raise RuntimeError('Signing password exists but private key is missing; restore the key instead of replacing its identity.')
        password_file.write_text(secrets.token_urlsafe(40)+'\n');password_file.chmod(0o600)
        env={**os.environ,'BYG_KEYSTORE_PASSWORD':password_file.read_text().strip()}
        subprocess.run(['keytool','-J-Xmx128m','-genkeypair','-keystore',str(key),'-storetype','PKCS12','-alias','byg-release','-storepass:env','BYG_KEYSTORE_PASSWORD','-keypass:env','BYG_KEYSTORE_PASSWORD','-keyalg','RSA','-keysize','3072','-sigalg','SHA256withRSA','-validity','10000','-dname','CN=SHAKIL, OU=BYG, O=BYG'],env=env,check=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
        key.chmod(0o600)
    env={**os.environ,'BYG_KEYSTORE_PASSWORD':password_file.read_text().strip(),'BYG_KEY_PASSWORD':password_file.read_text().strip()}
    command=['keytool','-J-Xmx128m','-exportcert','-keystore',str(key),'-alias','byg-release','-storepass:env','BYG_KEYSTORE_PASSWORD']
    der=subprocess.check_output(command,env=env,stderr=subprocess.DEVNULL);fingerprint=hashlib.sha256(der).hexdigest()
    pem=subprocess.check_output(command+['-rfc'],env=env,stderr=subprocess.DEVNULL)
    if public.exists() and public.read_bytes()!=pem:raise RuntimeError('Private BYG key does not match the project public certificate.')
    if not public.exists():public.write_bytes(pem)
    return key,'byg-release',env,fingerprint

if __name__=='__main__':
    _,_,_,fingerprint=identity();print('BYG public certificate SHA-256:',fingerprint)
