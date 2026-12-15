import { cp, mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';

const staticDirectory = path.resolve('src/main/resources/static');
const outputDirectory = path.resolve('dist');
const apiBaseUrl = (process.env.API_BASE_URL || '').trim().replace(/\/+$/, '');

if (process.env.VERCEL === '1' && !apiBaseUrl) {
    throw new Error('Set API_BASE_URL to the deployed Render service URL in Vercel project settings.');
}

if (apiBaseUrl) {
    const apiUrl = new URL(apiBaseUrl);
    if (apiUrl.protocol !== 'https:' && process.env.VERCEL === '1') {
        throw new Error('API_BASE_URL must use HTTPS for Vercel deployments.');
    }
}

await mkdir(outputDirectory, { recursive: true });
await cp(staticDirectory, outputDirectory, { recursive: true, force: true });
await writeFile(
    path.join(outputDirectory, 'js/config.js'),
    `window.PULSE_API_BASE_URL = ${JSON.stringify(apiBaseUrl)};\n`
);
