<?php

namespace App\Mail;

use App\Models\Report;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Mail\Mailable;
use Illuminate\Mail\Mailables\Content;
use Illuminate\Mail\Mailables\Envelope;

/** Tells an administrator a report came in. No names and none of its words: those stay in the portal. */
class ReportFiledMail extends Mailable implements ShouldQueue
{
    use Queueable;

    public readonly int $reportId;

    public readonly string $code;

    public readonly string $reason;

    public readonly bool $urgent;

    public function __construct(Report $report)
    {
        $this->reportId = $report->id;
        $this->code = (string) $report->errand->code;
        $this->reason = $report->reason->label();
        $this->urgent = $report->reason->isUrgent();
    }

    public function envelope(): Envelope
    {
        return new Envelope(subject: ($this->urgent ? 'Urgent report: ' : 'New report: ')."{$this->reason} ({$this->code})");
    }

    public function content(): Content
    {
        return new Content(
            view: 'mail.report-filed',
            text: 'mail.report-filed-text',
            with: [
                'due' => $this->urgent ? 'Look at it today.' : 'Answer it within '.config('patulod.reports.answer_days').' days.',
                'url' => rtrim(config('app.url'), '/')."/admin/reports/{$this->reportId}",
            ],
        );
    }
}
