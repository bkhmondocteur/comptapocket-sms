const https = require('https');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

function formatPrivateKey(rawKey) {
    if (!rawKey) return '';
    let k = rawKey.replace(/\\n/g, '\n').replace(/\\r/g, '');
    if (k.includes('+NSg1') && !k.includes('+NSg1p')) {
        k = k.replace('+NSg1', '+NSg1p');
    }
    const match = k.match(/-----BEGIN [A-Z ]+-----(.*?)-----END [A-Z ]+-----/s);
    if (match) {
        const base64Body = match[1].replace(/[^A-Za-z0-9+/=]/g, '');
        const chunked = base64Body.match(/.{1,64}/g).join('\n');
        return `-----BEGIN PRIVATE KEY-----\n${chunked}\n-----END PRIVATE KEY-----\n`;
    }
    return k;
}

function getServiceAccount() {
    let key;
    if (process.env.FIREBASE_SERVICE_ACCOUNT) {
        let raw = process.env.FIREBASE_SERVICE_ACCOUNT.trim();
        try {
            key = JSON.parse(raw);
        } catch (e) {
            key = JSON.parse(Buffer.from(raw, 'base64').toString('utf8'));
        }
    } else {
        const keyPath = path.join(__dirname, 'service-account.json');
        if (fs.existsSync(keyPath)) {
            key = JSON.parse(fs.readFileSync(keyPath, 'utf8'));
        }
    }
    if (!key) throw new Error("Clé de service Firebase introuvable.");
    if (key.private_key) key.private_key = formatPrivateKey(key.private_key);
    return key;
}

function getAccessToken(key) {
    return new Promise((resolve, reject) => {
        const now = Math.floor(Date.now() / 1000);
        const header = { alg: 'RS256', typ: 'JWT' };
        const claimSet = {
            iss: key.client_email,
            scope: 'https://www.googleapis.com/auth/cloud-platform https://www.googleapis.com/auth/firebase.messaging https://www.googleapis.com/auth/datastore',
            aud: 'https://oauth2.googleapis.com/token',
            exp: now + 3600,
            iat: now
        };
        const encode = (obj) => Buffer.from(JSON.stringify(obj)).toString('base64url');
        const signatureInput = `${encode(header)}.${encode(claimSet)}`;
        const signer = crypto.createSign('RSA-SHA256');
        signer.update(signatureInput);
        const jwt = `${signatureInput}.${signer.sign(key.private_key, 'base64url')}`;
        const postData = `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`;

        const req = https.request('https://oauth2.googleapis.com/token', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
                'Content-Length': Buffer.byteLength(postData)
            }
        }, res => {
            let d = ''; res.on('data', c => d += c);
            res.on('end', () => {
                const parsed = JSON.parse(d);
                if (parsed.access_token) resolve(parsed.access_token);
                else reject(new Error('Erreur auth Google: ' + d));
            });
        });
        req.on('error', reject);
        req.write(postData); req.end();
    });
}

function sendFcmPush(token, item, docId) {
    return new Promise((resolve, reject) => {
        const payload = {
            message: {
                token: item.targetFcmToken,
                android: { priority: "HIGH", ttl: "3600s" },
                data: {
                    action: "SEND_SMS",
                    reminderId: String(item.localId || 0),
                    cabinetId: String(item.cabinetId || ""),
                    cabinetName: String(item.cabinetName || ""),
                    telephone: String(item.telephone || ""),
                    clientName: String(item.clientName || ""),
                    category: String(item.category || "PERSONNE_PHYSIQUE"),
                    reminderType: String(item.reminderType || "DECLARATION_MENSUELLE"),
                    texteSms: String(item.texteSms || ""),
                    dueDate: String(item.dueDate || ""),
                    sendDate: String(item.sendDate || ""),
                    sendTime: String(item.sendTime || "09:00"),
                    language: String(item.language || "fr"),
                    firebaseKey: docId
                }
            }
        };

        const postData = JSON.stringify(payload);
        const req = https.request({
            hostname: 'fcm.googleapis.com',
            path: '/v1/projects/docpocket-rdv/messages:send',
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json',
                'Content-Length': Buffer.byteLength(postData)
            }
        }, res => {
            let body = '';
            res.on('data', d => body += d);
            res.on('end', () => {
                if (res.statusCode === 200) resolve(JSON.parse(body));
                else reject(new Error(`FCM ${res.statusCode}: ${body}`));
            });
        });
        req.on('error', reject);
        req.write(postData); req.end();
    });
}

function deleteDocInFirestore(token, docName) {
    return new Promise((resolve) => {
        const req = https.request({
            hostname: 'firestore.googleapis.com',
            path: `/v1/${docName}`,
            method: 'DELETE',
            headers: { 'Authorization': `Bearer ${token}` }
        }, res => {
            res.on('data', () => {});
            res.on('end', () => resolve(true));
        });
        req.on('error', () => resolve(false));
        req.end();
    });
}

// Requête filtrée runQuery : ne lit QUE les rappels réellement arrivés à échéance (1 seule lecture si 0 rappel dû !)
function queryDueReminders(token, nowMs) {
    return new Promise((resolve, reject) => {
        const queryBody = JSON.stringify({
            structuredQuery: {
                from: [{ collectionId: 'comptapocket_reminders' }],
                where: {
                    fieldFilter: {
                        field: { fieldPath: 'reminderTimestamp' },
                        op: 'LESS_THAN_OR_EQUAL',
                        value: { integerValue: String(nowMs + 60000) }
                    }
                },
                limit: 200
            }
        });

        const req = https.request({
            hostname: 'firestore.googleapis.com',
            path: '/v1/projects/docpocket-rdv/databases/(default)/documents:runQuery',
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json',
                'Content-Length': Buffer.byteLength(queryBody)
            }
        }, r => {
            let d = ''; r.on('data', c => d += c);
            r.on('end', () => {
                try {
                    const rows = JSON.parse(d);
                    const docs = Array.isArray(rows) ? rows.map(x => x.document).filter(Boolean) : [];
                    resolve(docs);
                } catch (e) {
                    reject(e);
                }
            });
        });
        req.on('error', reject);
        req.write(queryBody); req.end();
    });
}

module.exports = async function handler(req, res) {
    try {
        const key = getServiceAccount();
        const token = await getAccessToken(key);
        const now = Date.now();
        const todayStr = new Date(now + 3600000).toISOString().slice(0, 10);

        const docs = await queryDueReminders(token, now);
        const triggered = [];

        for (const doc of docs) {
            const fields = doc.fields || {};
            const smsEnvoye = fields.smsEnvoye?.booleanValue === true;
            const dueDate = fields.dueDate?.stringValue || '';
            const docName = doc.name;
            const docId = docName.split('/').pop();

            // Nettoyage immédiat des documents déjà envoyés ou expirés (échéance passée)
            if (smsEnvoye || (dueDate && todayStr > dueDate)) {
                await deleteDocInFirestore(token, docName);
                continue;
            }

            const item = {
                localId: fields.localId?.integerValue,
                cabinetId: fields.cabinetId?.stringValue || '',
                cabinetName: fields.cabinetName?.stringValue || '',
                telephone: fields.telephone?.stringValue,
                clientName: fields.clientName?.stringValue,
                category: fields.category?.stringValue || 'PERSONNE_PHYSIQUE',
                reminderType: fields.reminderType?.stringValue || 'DECLARATION_MENSUELLE',
                texteSms: fields.texteSms?.stringValue,
                dueDate: dueDate,
                sendDate: fields.sendDate?.stringValue,
                sendTime: fields.sendTime?.stringValue || '09:00',
                language: fields.language?.stringValue || 'fr',
                targetFcmToken: fields.targetFcmToken?.stringValue
            };

            if (!item.targetFcmToken || !item.telephone) {
                await deleteDocInFirestore(token, docName);
                continue;
            }

            try {
                const fcmResult = await sendFcmPush(token, item, docId);
                await deleteDocInFirestore(token, docName);
                triggered.push({ client: item.clientName, cabinet: item.cabinetId, type: item.reminderType, fcmId: fcmResult.name });
            } catch (sendErr) {
                triggered.push({ client: item.clientName, error: sendErr.message });
            }
        }

        return res.status(200).json({
            success: true,
            timestamp: new Date().toISOString(),
            dueDocsRead: docs.length,
            triggeredCount: triggered.length,
            details: triggered
        });
    } catch (error) {
        return res.status(500).json({
            success: false,
            error: error.message
        });
    }
};
