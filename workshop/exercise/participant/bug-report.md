# Support report: returned copies go to the wrong reader

At the desk we had three copies of the same book out on loan, and three readers waiting for it. They joined the waiting list in order: Alice, then Ben, then Clara.

We returned the three copies one after another, before anyone came to collect one. The first copy was set aside for Alice and the second for Ben. But the third was set aside for a reader who already had a copy waiting, while Clara was still waiting with no copy.

I'd expect the third copy to be set aside for Clara, so each reader has one to collect. Could you investigate and fix this? The first two returns looked fine.

To reproduce with the local service, create a book with three copies and four members. Check out all three copies to one member, then reserve the book for the other three in order. Return the copies in order without collecting the earlier holds. The return responses show whom each copy was set aside for. Use the generated IDs from the responses; see `docs/api.md` for the requests.
