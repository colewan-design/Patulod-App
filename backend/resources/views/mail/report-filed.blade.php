<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>{{ $reason }} ({{ $code }})</title>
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
                <p style="margin:0 0 18px;font-size:16px;line-height:1.5;">Someone sent a report about errand {{ $code }}: <strong>{{ $reason }}</strong>.</p>
                <p style="margin:0 0 18px;font-size:16px;line-height:1.5;">{{ $due }}</p>
                <p style="margin:0;font-size:16px;"><a href="{{ $url }}" style="color:#000000;font-weight:bold;">Open the report</a></p>
            </td>
        </tr>
    </table>
</body>
</html>
