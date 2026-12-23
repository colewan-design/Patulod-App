<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** Someone who left their email on the website to hear when Komyuter opens. */
#[Fillable(['email', 'audience'])]
class EarlyAccessSignup extends Model {}
