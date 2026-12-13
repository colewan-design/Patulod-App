<?php

namespace App\Enums;

enum ReportStatus: string
{
    case Open = 'open';
    /** An administrator did something about it. */
    case Resolved = 'resolved';
    /** An administrator read it and nothing was needed. */
    case Dismissed = 'dismissed';
}
