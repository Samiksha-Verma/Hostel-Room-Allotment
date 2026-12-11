package hostel;

/** One REST resource (e.g. /api/students). Returns an object that is serialised to JSON. */
interface Resource {
    Object handle(Req r) throws Exception;
}
