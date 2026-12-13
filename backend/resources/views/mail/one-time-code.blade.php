<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>{{ $code }} is your Komyuter code</title>
</head>
<body style="margin:0;padding:24px;background:#f3f3f3;font-family:Arial,Helvetica,sans-serif;color:#0b0b0b;">
    <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:20px;overflow:hidden;">
        <tr>
            <td style="background:#000000;padding:20px 28px;">
                <span style="display:inline-block;background:#d5e970;color:#000000;font-weight:bold;font-size:20px;padding:2px 10px;border-radius:6px;">Komyuter</span>
            </td>
        </tr>
        <tr>
            <td style="padding:28px;">
                <p style="margin:0 0 18px;font-size:16px;line-height:1.5;">{{ $intro }}</p>
                <p style="margin:0 0 18px;font-size:36px;font-weight:bold;letter-spacing:8px;">{{ $code }}</p>
                <p style="margin:0 0 8px;font-size:14px;line-height:1.5;color:#6b6b6b;">It works once, for the next {{ $minutes }} minutes.</p>
                <p style="margin:0;font-size:14px;line-height:1.5;color:#6b6b6b;">If you didn't ask for it, ignore this email. Komyuter will never ask you for this code by call or message.</p>
            </td>
        </tr>
    </table>
</body>
</html>
