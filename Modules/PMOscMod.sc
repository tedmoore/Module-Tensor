PMOscMod : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {

			// Synthesis Algorithm Designed by Chris Kiefer

			SynthDef(\MT_PMOscMod,{
				arg outBus, gate = 1, pauseGate = 1, cb;
				var p = In.kr(cb,9);
				var op1, op2, sig;

				p = p.collect{
					arg val;
					LFDNoise1.kr(0.1.dup(2),0.001,val);
				};

				op1 = PMOscOS.ar(p[0].linexp(0,1,20,2000), p[1].linexp(0,1,0.1,2000), p[2]*pi*2,0,2);
				op2 = PMOscOS.ar(p[3].linexp(0,1,0.1,200),p[4].linexp(0,1,0.1,2000), p[5]*pi*2, op1,2);
				sig = PMOscOS.ar(p[6].linexp(0,1,0.1,200),p[7].linexp(0,1,0.1,2000), p[8]*pi*2, op2,2);

				// sig = Limiter.ar(sig,-3.dbamp);

				sig = Normalizer.ar(sig);

				sig = sig * PauseFreeGate(gate,pauseGate);

				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,9);

		synth = Synth(\MT_PMOscMod,[\outBus,outBus_,\cb,cb],target);

		3.collect{
			arg i;
			["Op% Car","Op% Mod","Op% I"].collect{
				arg str;
				str.format(i+1);
			};
		}.flatten.do{
			arg name, i;
			this.addSlider(
				label: name.asSymbol,
				controlSpec: nil.asSpec,
				action: nil,
				initVal: 0,
				initAction: true,
				synthParamTarget: SynthParamTarget(cb.subBus(i),synth)
			);
		};

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}