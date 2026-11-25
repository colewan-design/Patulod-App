<?php

namespace App\Enums;

/** What a user may do. Every account is a customer; the rider role needs approval. */
enum Role: string
{
    case Customer = 'customer';
    case Rider = 'rider';
    case Admin = 'admin';
}
