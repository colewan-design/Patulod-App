<?php

namespace App\Enums;

/** What an emailed one-time code unlocks. A code for one purpose never works for another. */
enum CodePurpose: string
{
    /** Customers and riders: the code is the whole sign-in (and sign-up). */
    case SignIn = 'sign_in';

    /** Administrators: the second factor after their password. */
    case AdminLogin = 'admin_login';

    /** Someone moving their account to another address: the code goes to the new one. */
    case ChangeEmail = 'change_email';
}
